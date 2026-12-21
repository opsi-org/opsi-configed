/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.table;

import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.SortOrder;

public sealed interface GenericTableViewMsg
		permits GenericTableViewMsg.CellEdited, GenericTableViewMsg.MultipleCellsEdited,
		GenericTableViewMsg.MultipleCellsRefreshed,
		GenericTableViewMsg.ToggleColumn, GenericTableViewMsg.ChangeSelection, GenericTableViewMsg.AddRow,
		GenericTableViewMsg.DeleteRows, GenericTableViewMsg.ChangeOriginalSnapshot, GenericTableViewMsg.ChangeSortOrder,
		GenericTableViewMsg.ResizeColumns, GenericTableViewMsg.ApplyRowFilter, GenericTableViewMsg.InvertSelection {
	record CellEdited(int rowIdx, int colIdx, Object newValue) implements GenericTableViewMsg {
	}

	record MultipleCellsEdited(List<CellEdited> edits) implements GenericTableViewMsg {
	}

	/**
	 * Cell values that were changed from outside (e.g. by the server). In
	 * contrast to {@link MultipleCellsEdited} the row states are kept, so the
	 * rows are not marked as modified by the user.
	 */
	record MultipleCellsRefreshed(List<CellEdited> edits) implements GenericTableViewMsg {
	}

	record ToggleColumn(String columnKey) implements GenericTableViewMsg {

	}

	record ChangeSelection(Set<String> selectedRows) implements GenericTableViewMsg {

	}

	record AddRow(Map<String, Object> data) implements GenericTableViewMsg {

	}

	record DeleteRows(List<String> rowIdx) implements GenericTableViewMsg {

	}

	record ChangeSortOrder(Map<String, SortOrder> sortKeys) implements GenericTableViewMsg {
	}

	record ResizeColumns(Map<String, Integer> columnWidths) implements GenericTableViewMsg {
	}

	record ApplyRowFilter(String columnKey, Set<String> filterValues, boolean selectFilteredRows)
			implements GenericTableViewMsg {
	}

	record ChangeOriginalSnapshot(List<Map<String, Object>> originalSnapshot) implements GenericTableViewMsg {
	}

	record InvertSelection() implements GenericTableViewMsg {
	}
}
