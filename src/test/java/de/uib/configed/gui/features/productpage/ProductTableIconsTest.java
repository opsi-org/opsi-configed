/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

import org.junit.jupiter.api.Test;

class ProductTableIconsTest {
	@Test
	void loadsVisibleRowsAsynchronouslyAndCachesMissingIcons() throws Exception {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB), "png", output);
		byte[] image = output.toByteArray();
		ConcurrentLinkedQueue<String> requests = new ConcurrentLinkedQueue<>();
		CountDownLatch firstFetched = new CountDownLatch(1);
		CountDownLatch secondFetched = new CountDownLatch(1);
		AtomicReference<ProductTableIcons> icons = new AtomicReference<>();
		AtomicReference<JViewport> viewport = new AtomicReference<>();
		AtomicReference<JTable> table = new AtomicReference<>();

		SwingUtilities.invokeAndWait(() -> {
			JTable currentTable = visibleTable(new Object[][] { { "first" }, { "second" } });
			currentTable.setRowHeight(20);
			currentTable.setSize(100, 40);
			JViewport currentViewport = new JViewport();
			currentViewport.setSize(new Dimension(100, 20));
			currentViewport.setView(currentTable);
			ProductTableIcons loader = new ProductTableIcons(currentTable, currentViewport, id -> {
				assertFalse(SwingUtilities.isEventDispatchThread());
				requests.add(id);
				if ("first".equals(id)) {
					firstFetched.countDown();
					return List.of(Map.of("productId", id, "productVersion", "1", "packageVersion", "1", "variant",
							"default", "mediaType", "image/png", "data", image));
				}
				secondFetched.countDown();
				return List.of();
			});
			icons.set(loader);
			viewport.set(currentViewport);
			table.set(currentTable);
			loader.setProducts(Map.of("first", Map.of("productVersion", "1", "packageVersion", "1"), "second",
					Map.of("productVersion", "1", "packageVersion", "1")));
		});

		assertTrue(firstFetched.await(5, TimeUnit.SECONDS));
		waitForIcon(icons.get());
		assertEquals(List.of("first"), List.copyOf(requests));
		SwingUtilities.invokeAndWait(() -> {
			assertEquals(16, icons.get().getIcon(0).getIconWidth());
			assertEquals(8, icons.get().getIcon(0).getIconHeight());
			viewport.get().setViewPosition(new Point(0, 20));
		});
		assertTrue(secondFetched.await(5, TimeUnit.SECONDS));
		SwingUtilities.invokeAndWait(() -> {
			assertNull(icons.get().getIcon(1));
			viewport.get().setViewPosition(new Point(0, 0));
			TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>((DefaultTableModel) table.get().getModel());
			table.get().setRowSorter(sorter);
			sorter.toggleSortOrder(0);
			sorter.toggleSortOrder(0);
			assertNull(icons.get().getIcon(0));
			assertNotNull(icons.get().getIcon(1));
		});
		assertEquals(2, requests.size());
	}

	@Test
	void ignoresOldVersionAfterProductsAreRefreshed() throws Exception {
		ByteArrayOutputStream oldOutput = new ByteArrayOutputStream();
		ByteArrayOutputStream newOutput = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), "png", oldOutput);
		ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB), "png", newOutput);
		byte[] oldImage = oldOutput.toByteArray();
		byte[] newImage = newOutput.toByteArray();
		CountDownLatch oldStarted = new CountDownLatch(1);
		CountDownLatch releaseOld = new CountDownLatch(1);
		CountDownLatch oldReturned = new CountDownLatch(1);
		CountDownLatch newStarted = new CountDownLatch(1);
		AtomicInteger calls = new AtomicInteger();
		AtomicReference<ProductTableIcons> loader = new AtomicReference<>();
		try {
			SwingUtilities.invokeAndWait(() -> {
				JTable table = visibleTable(new Object[][] { { "product" } });
				table.setRowHeight(20);
				table.setSize(100, 20);
				JViewport viewport = new JViewport();
				viewport.setSize(100, 20);
				viewport.setView(table);
				ProductTableIcons icons = new ProductTableIcons(table, viewport, id -> {
					boolean old = calls.getAndIncrement() == 0;
					if (old) {
						oldStarted.countDown();
						try {
							if (!releaseOld.await(5, TimeUnit.SECONDS)) {
								throw new IllegalStateException("Timed out waiting for old request");
							}
						} catch (InterruptedException e) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(e);
						} finally {
							oldReturned.countDown();
						}
					} else {
						newStarted.countDown();
					}
					return List.of(Map.of("productId", id, "productVersion", old ? "1" : "2", "packageVersion",
							"1", "variant", "default", "mediaType", "image/png", "data", old ? oldImage : newImage));
				});
				loader.set(icons);
				icons.setProducts(Map.of("product", Map.of("productVersion", "1", "packageVersion", "1")));
			});
			assertTrue(oldStarted.await(5, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(() -> loader.get()
					.setProducts(Map.of("product", Map.of("productVersion", "2", "packageVersion", "1"))));
			assertTrue(newStarted.await(5, TimeUnit.SECONDS));
			waitForIcon(loader.get());
			releaseOld.countDown();
			assertTrue(oldReturned.await(5, TimeUnit.SECONDS));
			Thread.sleep(200);
			SwingUtilities.invokeAndWait(() -> assertEquals(8, loader.get().getIcon(0).getIconWidth()));
			assertEquals(2, calls.get());
		} finally {
			releaseOld.countDown();
		}
	}

	@Test
	void depotRowsUseTheirOwnVersionsAfterSortingAndFiltering() throws Exception {
		ByteArrayOutputStream oldOutput = new ByteArrayOutputStream();
		ByteArrayOutputStream newOutput = new ByteArrayOutputStream();
		ByteArrayOutputStream packageOutput = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB), "png", oldOutput);
		ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), "png", newOutput);
		ImageIO.write(new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB), "png", packageOutput);
		List<Map<String, Object>> results = List.of(
				Map.of("productId", "product", "productVersion", "1", "packageVersion", "1", "variant", "default",
						"mediaType", "image/png", "data", oldOutput.toByteArray()),
				Map.of("productId", "product", "productVersion", "2", "packageVersion", "1", "variant", "default",
						"mediaType", "image/png", "data", newOutput.toByteArray()),
				Map.of("productId", "product", "productVersion", "2", "packageVersion", "2", "variant", "default",
						"mediaType", "image/png", "data", packageOutput.toByteArray()));
		AtomicReference<ProductTableIcons> icons = new AtomicReference<>();
		AtomicReference<JTable> tableRef = new AtomicReference<>();
		List<String> columns = List.of("Icon", "productId", "productVersion", "packageVersion");
		SwingUtilities.invokeAndWait(() -> {
			JTable table = new JTable(new DefaultTableModel(
					new Object[][] { { "", "product", "1", "1" }, { "", "product", "2", "1" },
							{ "", "product", "2", "2" },
							{ "", "missing", "1", "1" } },
					new Object[] { "Icon", "productId", "productVersion", "packageVersion" })) {
				@Override
				public boolean isShowing() {
					return true;
				}
			};
			table.setRowHeight(20);
			table.setSize(300, 80);
			JViewport viewport = new JViewport();
			viewport.setSize(300, 80);
			viewport.setView(table);
			ProductTableIcons loader = new ProductTableIcons(table, viewport, id -> results,
					row -> PanelProductProperties.productAt(table, row, columns));
			PanelProductProperties.configureIconColumn(table, loader);
			loader.invalidate();
			icons.set(loader);
			tableRef.set(table);
		});
		waitForIcon(icons.get());
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
		AtomicReference<Boolean> secondLoaded = new AtomicReference<>(false);
		while (System.nanoTime() < deadline && !secondLoaded.get()) {
			SwingUtilities.invokeAndWait(
					() -> secondLoaded.set(icons.get().getIcon(1) != null && icons.get().getIcon(2) != null));
			if (!secondLoaded.get()) {
				Thread.sleep(10);
			}
		}
		assertTrue(secondLoaded.get());
		SwingUtilities.invokeAndWait(() -> {
			JTable table = tableRef.get();
			assertEquals(8, icons.get().getIcon(0).getIconWidth());
			assertEquals(16, icons.get().getIcon(1).getIconWidth());
			assertEquals(12, icons.get().getIcon(2).getIconWidth());
			assertNull(icons.get().getIcon(3));
			TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>((DefaultTableModel) table.getModel());
			table.setRowSorter(sorter);
			sorter.setRowFilter(javax.swing.RowFilter.regexFilter("^product$", 1));
			sorter.toggleSortOrder(2);
			sorter.toggleSortOrder(2);
			assertEquals("2", PanelProductProperties.productAt(table, 0, columns).productVersion());
			assertEquals(16, icons.get().getIcon(0).getIconWidth());
			assertEquals(12, icons.get().getIcon(1).getIconWidth());
			assertEquals(8, icons.get().getIcon(2).getIconWidth());
			assertEquals(ProductTableColumnFactory.PRODUCT_ICON_COLUMN,
					table.getColumnModel().getColumn(0).getIdentifier());
		});
	}

	private static JTable visibleTable(Object[][] rows) {
		return new JTable(new DefaultTableModel(rows, new Object[] { "productId" })) {
			@Override
			public boolean isShowing() {
				return true;
			}
		};
	}

	private static void waitForIcon(ProductTableIcons icons) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
		AtomicReference<Boolean> loaded = new AtomicReference<>(false);
		while (System.nanoTime() < deadline) {
			SwingUtilities.invokeAndWait(() -> loaded.set(icons.getIcon(0) != null));
			if (loaded.get()) {
				return;
			}
			Thread.sleep(10);
		}
		assertTrue(loaded.get(), "Timed out waiting for icon");
	}
}
