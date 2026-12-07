/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.share.table;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.StringWriter;
import java.util.Set;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.junit.jupiter.api.Test;

class ExporterToCSVTest {
	@Test
	void excludesIconColumnFromHeadersAndRows() throws Exception {
		JTable table = new JTable(new DefaultTableModel(new Object[][] { { null, "product", "name" } },
				new Object[] { "Icon", "ID", "Name" }));
		table.getColumnModel().getColumn(0).setIdentifier("productIcon");
		ExporterToCSV exporter = new ExporterToCSV(table, Set.of("productIcon"));
		StringWriter output = new StringWriter();
		try (CSVPrinter printer = new CSVPrinter(output, CSVFormat.DEFAULT)) {
			exporter.writeHeader(printer);
			exporter.writeRows(printer, false);
		}
		assertEquals("ID,Name\r\nproduct,name\r\n", output.toString());
	}
}
