/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.table.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;

import org.junit.jupiter.api.Test;

import de.uib.configed.gui.features.table.GenericTableViewModel;
import de.uib.configed.gui.features.table.GenericTableViewMsg;
import de.uib.configed.gui.features.table.GenericTableViewUpdate;
import de.uib.configed.gui.features.table.TableColumnConfig;
import de.uib.configed.gui.features.table.TableConfig;

class ColumnVisibilityMenuTest {
	@Test
	void headerAndRowMenusStayInSyncWithoutTogglingOnOpen() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			List<TableColumnConfig> columns = List.of(
					TableColumnConfig.builder().key("fixed").header("Fixed").toggleable(false).visible(true).build(),
					TableColumnConfig.builder().key("cache").header("Cache").visible(false).build());
			AtomicReference<GenericTableViewModel> model = new AtomicReference<>(GenericTableViewModel.builder()
					.columns(columns).tableConfig(TableConfig.builder().build()).build());
			List<GenericTableViewMsg> messages = new ArrayList<>();
			AtomicReference<GenericTable> tableRef = new AtomicReference<>();
			GenericTable table = new GenericTable(model.get(), message -> {
				messages.add(message);
				if (message instanceof GenericTableViewMsg.ToggleColumn) {
					model.set(GenericTableViewUpdate.update(message, model.get()).model());
					tableRef.get().updateTable(model.get());
				}
			}, null, null);
			tableRef.set(table);
			table.initialize();

			JPopupMenu header = table.getPopupMenu();
			JMenu row = table.createColumnVisibilityMenu("Visible columns");
			assertEquals(1, header.getComponentCount());
			assertEquals(1, row.getItemCount());
			JCheckBoxMenuItem headerItem = (JCheckBoxMenuItem) header.getComponent(0);
			JCheckBoxMenuItem rowItem = (JCheckBoxMenuItem) row.getItem(0);

			headerItem.doClick();
			assertTrue(model.get().getColumnByKey("cache").isVisible());
			int messageCount = messages.size();
			open(row.getPopupMenu());
			assertTrue(rowItem.isSelected());
			assertEquals(messageCount, messages.size());

			rowItem.doClick();
			assertFalse(model.get().getColumnByKey("cache").isVisible());
			messageCount = messages.size();
			open(header);
			assertFalse(headerItem.isSelected());
			assertEquals(messageCount, messages.size());
		});
	}

	private static void open(JPopupMenu menu) {
		PopupMenuEvent event = new PopupMenuEvent(menu);
		for (var listener : menu.getPopupMenuListeners()) {
			listener.popupMenuWillBecomeVisible(event);
		}
	}
}
