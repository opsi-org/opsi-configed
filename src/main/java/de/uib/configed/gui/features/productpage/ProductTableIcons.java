/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.beans.PropertyChangeEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;

import javax.swing.ImageIcon;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.RowSorter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.RowSorterListener;

import de.uib.configed.core.domain.productstate.ProductState;
import de.uib.configed.core.domain.serverdata.dataservice.ProductIconCache;
import de.uib.configed.gui.share.SwingUtils;
import de.uib.configed.gui.share.table.gui.ColorTableCellRenderer;
import de.uib.configed.share.logging.Logging;

class ProductTableIcons {
	static final int ICON_SIZE = 16;
	private static final int MAX_REQUESTS = 4;

	record ProductKey(String id, String productVersion, String packageVersion) {
	}

	private record Request(ProductKey product, long generation) {
	}

	static class Renderer extends ColorTableCellRenderer {
		private final IntFunction<ImageIcon> iconAt;

		Renderer(IntFunction<ImageIcon> iconAt) {
			this.iconAt = iconAt;
			super.setHorizontalAlignment(SwingConstants.CENTER);
		}

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
				int row, int column) {
			super.getTableCellRendererComponent(table, null, selected, focused, row, column);
			setIcon(iconAt.apply(row));
			return this;
		}
	}

	private final JTable table;
	private final JViewport viewport;
	private final ProductIconCache icons;
	private final IntFunction<ProductKey> rowProduct;
	private final Map<ProductKey, Optional<ImageIcon>> cache = new HashMap<>();
	private final Set<Request> pending = new HashSet<>();
	private final Set<ProductKey> failed = new HashSet<>();
	private final RowSorterListener sorterListener = event -> retryVisibleRows();
	private Map<String, ProductKey> products = Map.of();
	private long generation;
	private long cacheGeneration;
	private boolean scheduled;

	ProductTableIcons(JTable table, JViewport viewport, ProductIconCache icons) {
		this(table, viewport, icons, null);
	}

	ProductTableIcons(JTable table, JViewport viewport, ProductIconCache icons,
			IntFunction<ProductKey> rowProduct) {
		this.table = table;
		this.viewport = viewport;
		this.icons = icons;
		cacheGeneration = icons.generation();
		this.rowProduct = rowProduct == null ? this::productFromMap : rowProduct;
		viewport.addChangeListener(event -> retryVisibleRows());
		table.addPropertyChangeListener("model", event -> retryVisibleRows());
		table.addPropertyChangeListener("rowSorter", (PropertyChangeEvent event) -> {
			if (event.getOldValue() instanceof RowSorter<?> oldSorter) {
				oldSorter.removeRowSorterListener(sorterListener);
			}
			if (event.getNewValue() instanceof RowSorter<?> newSorter) {
				newSorter.addRowSorterListener(sorterListener);
			}
			retryVisibleRows();
		});
		if (table.getRowSorter() != null) {
			table.getRowSorter().addRowSorterListener(sorterListener);
		}
		table.addHierarchyListener((HierarchyEvent event) -> {
			if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
				retryVisibleRows();
			}
		});
		viewport.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent event) {
				retryVisibleRows();
			}
		});
	}

	void setProducts(Map<String, Map<String, Object>> productInfos) {
		Map<String, ProductKey> newProducts = new HashMap<>();
		for (Map.Entry<String, Map<String, Object>> entry : productInfos.entrySet()) {
			Object productVersion = entry.getValue().get(ProductState.KEY_PRODUCT_VERSION);
			Object packageVersion = entry.getValue().get(ProductState.KEY_PACKAGE_VERSION);
			if (productVersion instanceof String version && packageVersion instanceof String packageVersionString) {
				newProducts.put(entry.getKey(), new ProductKey(entry.getKey(), version, packageVersionString));
			}
		}
		products = newProducts;
		invalidate();
	}

	void invalidate() {
		cache.clear();
		failed.clear();
		generation++;
		scheduleVisibleRows();
	}

	ImageIcon getIcon(int viewRow) {
		checkCacheGeneration();
		ProductKey product = productAt(viewRow);
		return cache.getOrDefault(product, Optional.empty()).orElse(null);
	}

	private ProductKey productAt(int viewRow) {
		if (viewRow < 0 || viewRow >= table.getRowCount()) {
			return null;
		}
		return rowProduct.apply(viewRow);
	}

	private ProductKey productFromMap(int viewRow) {
		for (int column = 0; column < table.getColumnCount(); column++) {
			if (ProductState.KEY_PRODUCT_ID.equals(table.getColumnModel().getColumn(column).getIdentifier())) {
				return products.get(table.getValueAt(viewRow, column));
			}
		}
		return null;
	}

	private void scheduleVisibleRows() {
		if (!scheduled) {
			scheduled = true;
			SwingUtilities.invokeLater(() -> {
				scheduled = false;
				loadVisibleRows();
			});
		}
	}

	private void retryVisibleRows() {
		failed.clear();
		scheduleVisibleRows();
	}

	private void loadVisibleRows() {
		checkCacheGeneration();
		if (!table.isShowing() || table.getRowCount() == 0 || viewport.getWidth() <= 0 || viewport.getHeight() <= 0) {
			return;
		}
		Rectangle visible = viewport.getViewRect();
		int first = table.rowAtPoint(visible.getLocation());
		if (first < 0) {
			return;
		}
		int last = table.rowAtPoint(new Point(visible.x, visible.y + visible.height - 1));
		if (last < 0) {
			last = table.getRowCount() - 1;
		}
		for (int row = first; row <= last && pending.size() < MAX_REQUESTS; row++) {
			ProductKey product = productAt(row);
			Request request = new Request(product, generation);
			if (product != null && !cache.containsKey(product) && !failed.contains(product) && pending.add(request)) {
				load(request);
			}
		}
	}

	private void load(Request request) {
		ProductKey product = request.product();
		SwingUtils.runSwingWorker(() -> {
			return ProductIconLoader.scaleIcon(icons.get(product.id(), product.productVersion(),
					product.packageVersion()), ICON_SIZE);
		}, (ImageIcon icon) -> finish(request, icon, false), (Exception error) -> {
			Logging.warning(this, error, "Could not load product icon for ", product.id());
			finish(request, null, true);
		});
	}

	private void finish(Request request, ImageIcon icon, boolean loadFailed) {
		pending.remove(request);
		checkCacheGeneration();
		if (request.generation() == generation) {
			if (loadFailed) {
				failed.add(request.product());
			} else {
				cache.put(request.product(), Optional.ofNullable(icon));
			}
			table.repaint();
		}
		scheduleVisibleRows();
	}

	private void checkCacheGeneration() {
		long currentGeneration = icons.generation();
		if (cacheGeneration != currentGeneration) {
			cacheGeneration = currentGeneration;
			invalidate();
		}
	}
}
