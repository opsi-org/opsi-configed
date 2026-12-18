/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.data;

import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import javax.swing.Timer;

import de.uib.configed.core.domain.productstate.ProductState;
import de.uib.configed.core.domain.serverdata.OpsiServiceNOMPersistenceController;
import de.uib.configed.core.domain.serverdata.PersistenceControllerFactory;
import de.uib.configed.gui.ConfigedMain;
import de.uib.configed.gui.features.productpage.PanelProductSettings;
import de.uib.configed.gui.features.productpage.ProductTable;
import de.uib.configed.gui.features.table.GenericTableViewComponent;
import de.uib.configed.gui.features.table.GenericTableViewMsg;
import de.uib.configed.gui.features.table.RowData;
import de.uib.configed.gui.type.OpsiPackage;
import de.uib.configed.share.logging.Logging;

public class InstallationStateUpdateManager {
	private static final int UPDATE_DELAY_MS = 200;
	private static final int MAX_CELL_EDIT_PRODUCTS = 20;

	// clientId -> productType -> productIds. Written by the messagebus thread, drained on the EDT.
	private final Object pendingLock = new Object();
	private Map<String, Map<String, TreeSet<String>>> productsToUpdate = new HashMap<>();
	private final Timer swingTimer;

	private PanelProductSettings tableLocalbootProducts;
	private PanelProductSettings tableNetbootProducts;

	private ConfigedMain configedMain;

	private OpsiServiceNOMPersistenceController persistenceController = PersistenceControllerFactory
			.getPersistenceController();

	public InstallationStateUpdateManager(ConfigedMain configedMain, PanelProductSettings tableLocalbootProducts,
			PanelProductSettings tableNetbootProducts) {
		this.configedMain = configedMain;
		this.tableLocalbootProducts = tableLocalbootProducts;
		this.tableNetbootProducts = tableNetbootProducts;

		swingTimer = new Timer(UPDATE_DELAY_MS, (ActionEvent e) -> processPendingUpdates());
		swingTimer.setRepeats(false);
	}

	public void updateProductTableForClient(String clientId, List<String> attributes, String productType,
			Set<String> productIds) {
		PanelProductSettings panel = getPanelForProductType(productType);
		if (panel == null || productIds.isEmpty()) {
			Logging.notice(this,
					"Cannot update table because the Product table with the product to update is not open");
			return;
		}

		ProductTable tableProducts = panel.getProductTable();
		if (productIds.size() < MAX_CELL_EDIT_PRODUCTS) {
			applyMultipleCellEdits(clientId, new TreeSet<>(productIds), attributes, tableProducts);
		} else {
			tableProducts.updateTable(clientId, attributes);
		}
	}

	private PanelProductSettings getPanelForProductType(String productType) {
		if (OpsiPackage.LOCALBOOT_PRODUCT_SERVER_STRING.equals(productType)) {
			return tableLocalbootProducts;
		}
		if (OpsiPackage.NETBOOT_PRODUCT_SERVER_STRING.equals(productType)) {
			return tableNetbootProducts;
		}
		return null;
	}

	private void applyMultipleCellEdits(String clientId, TreeSet<String> productIds, List<String> attributes,
			ProductTable tableProducts) {

		if (productIds.isEmpty() || attributes.isEmpty()) {
			return;
		}

		List<Map<String, String>> productInfos = persistenceController.getDataServices().product
				.getProductInfos(productIds, clientId, attributes);

		Logging.notice(this, "Fetched product infos for ", productIds, " with attributes ", attributes, ": ",
				productInfos);
		tableProducts.mergeClientProductStates(clientId, productIds, productInfos);
		GenericTableViewComponent tableComponent = tableProducts.getTableViewComponent();

		Map<String, Map<String, Object>> productValueMap = new HashMap<>();
		for (String productId : productIds) {
			Map<String, Object> row = tableProducts.buildRow(productId);
			if (row != null) {
				productValueMap.put(productId, row);
			}
		}

		Map<String, Integer> productIdToRowIndex = new HashMap<>();
		for (int rowIdx = 0; rowIdx < tableComponent.getRowCount(); rowIdx++) {
			RowData rowData = tableComponent.getRowByModelIndex(rowIdx);
			String productId = rowData.getValue(ProductState.KEY_PRODUCT_ID, String.class);
			if (productValueMap.containsKey(productId)) {
				productIdToRowIndex.put(productId, rowIdx);
			}
		}

		List<GenericTableViewMsg.CellEdited> edits = computeCellEdits(productIdToRowIndex, attributes, productValueMap,
				tableComponent);

		Logging.notice(this, "Computed cell edits ", edits);
		if (!edits.isEmpty()) {
			tableComponent.dispatch(new GenericTableViewMsg.MultipleCellsRefreshed(edits));
		}
	}

	private static List<GenericTableViewMsg.CellEdited> computeCellEdits(Map<String, Integer> productIdToRowIndex,
			List<String> attributes, Map<String, Map<String, Object>> productValueMap,
			GenericTableViewComponent tableComponent) {
		List<GenericTableViewMsg.CellEdited> edits = new ArrayList<>();
		for (Map.Entry<String, Map<String, Object>> entry : productValueMap.entrySet()) {
			String productId = entry.getKey();
			Map<String, Object> newValues = entry.getValue();
			Integer rowIdxOpt = productIdToRowIndex.get(productId);

			if (rowIdxOpt == null) {
				continue;
			}

			int rowIdx = rowIdxOpt;
			RowData rowData = tableComponent.getRowByModelIndex(rowIdx);

			for (String attr : attributes) {
				Object currentValue = rowData.getValue(attr, Object.class);
				Object newValue = newValues.get(attr);

				int colIdx = tableComponent.findColumnIndexByKey(attr);
				if (!Objects.equals(currentValue, newValue) && colIdx >= 0) {
					edits.add(new GenericTableViewMsg.CellEdited(rowIdx, colIdx, newValue));
				}
			}
		}

		return edits;
	}

	public void updateProductStates(Map<String, Map<String, Map<String, String>>> collectChangedProductStates,
			int productType) {
		Logging.info(this, "updateProductStates: collectChangedProductStates  ", collectChangedProductStates);

		if (collectChangedProductStates != null && !collectChangedProductStates.isEmpty()) {
			for (Entry<String, Map<String, Map<String, String>>> changedClientState : collectChangedProductStates
					.entrySet()) {
				Map<String, Map<String, String>> clientValues = changedClientState.getValue();

				Logging.debug(this, "updateProductStates, collectChangedProductStates , client ",
						changedClientState.getKey(), " values ", clientValues);

				if (clientValues.keySet() == null || clientValues.isEmpty()) {
					continue;
				}

				for (Entry<String, Map<String, String>> productState : clientValues.entrySet()) {
					Map<String, String> productValues = productState.getValue();

					persistenceController.getDataServices().product.updateProductOnClient(changedClientState.getKey(),
							productState.getKey(), productType, productValues);
				}
			}

			// send the collected items
			persistenceController.getDataServices().product.updateProductOnClients();
		}

		clearCollectChangedStates(productType);
	}

	private void clearCollectChangedStates(int productType) {
		if (OpsiPackage.TYPE_LOCALBOOT == productType) {
			tableLocalbootProducts.getProductTable().clearProductChangedStates();
		}

		if (OpsiPackage.TYPE_NETBOOT == productType) {
			tableNetbootProducts.getProductTable().clearProductChangedStates();
		}
	}

	public void updateProduct(Map<String, Object> data) {
		String productId = (String) data.get("productId");
		String clientId = (String) data.get("clientId");
		String productType = (String) data.get("productType");

		synchronized (pendingLock) {
			productsToUpdate.computeIfAbsent(clientId, k -> new HashMap<>())
					.computeIfAbsent(productType, k -> new TreeSet<>()).add(productId);
		}

		// Events arriving while the timer is running are collected and handled by this
		// timer run, or by the next one, so no event can be lost or starved.
		if (!swingTimer.isRunning()) {
			swingTimer.start();
		}
	}

	private void processPendingUpdates() {
		Map<String, Map<String, TreeSet<String>>> pending;
		synchronized (pendingLock) {
			pending = productsToUpdate;
			productsToUpdate = new HashMap<>();
		}

		List<String> selectedClients = configedMain.getSelectedClients();
		Logging.notice(this, "Processing pending product updates ", pending, " for selected clients ",
				selectedClients);
		if (selectedClients.size() != 1) {
			return;
		}

		String clientId = selectedClients.get(0);
		Map<String, TreeSet<String>> clientProducts = pending.get(clientId);
		if (clientProducts == null) {
			return;
		}

		for (Entry<String, TreeSet<String>> entry : clientProducts.entrySet()) {
			String productType = entry.getKey();
			ConfigedMain.getMainFrame().getMainPanelManager().getClientConfiguration().getProductPageManager()
					.updateProductTableForClient(clientId, productType, entry.getValue());

			PanelProductSettings panel = getPanelForProductType(productType);
			if (panel != null) {
				panel.restoreFilterState();
			}
		}
	}
}
