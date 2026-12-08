/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.share.table;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.swing.JTable;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.QuoteMode;

import com.formdev.flatlaf.util.SystemFileChooser.FileNameExtensionFilter;

import de.uib.configed.share.logging.Logging;

public class ExporterToCSV extends AbstractExportTable {
	private static final String CSV_SEPARATOR = ";";
	private static final Character STRING_DELIMITER = '"';
	private static final String THIS_EXTENSION = ".csv";
	private final Set<String> excludedColumnIdentifiers;

	public ExporterToCSV(JTable table) {
		this(table, Set.of());
	}

	public ExporterToCSV(JTable table, Set<String> excludedColumnIdentifiers) {
		super(table);
		this.excludedColumnIdentifiers = Set.copyOf(excludedColumnIdentifiers);

		extensionFilter = new FileNameExtensionFilter("CSV", "csv");

		extension = THIS_EXTENSION;
	}

	@Override
	public boolean execute(String fileName, boolean onlySelectedRows) {
		Logging.info(this, "toCSV fileName, onlySelectedRows, csvSep ", "\"", fileName, "\", ", onlySelectedRows,
				"\", ", "\"", CSV_SEPARATOR, "\"");

		Boolean selectedOnly = checkSelection(onlySelectedRows);
		if (selectedOnly == null) {
			return false;
		}

		if ((fileName = checkFile(fileName, extensionFilter, OverwriteDecision.CONTINUE)) != null) {
			return writeToCSVFile(fileName, selectedOnly);
		}

		return true;
	}

	private boolean writeToCSVFile(String fileName, boolean selectedOnly) {
		CSVFormat csvFormat = CSVFormat.DEFAULT.builder().setQuote(STRING_DELIMITER).setQuoteMode(QuoteMode.ALL)
				.setDelimiter(CSV_SEPARATOR).get();
		try (BufferedWriter writer = Files.newBufferedWriter(new File(fileName).toPath(), StandardCharsets.UTF_8);
				CSVPrinter printer = new CSVPrinter(writer, csvFormat)) {
			writeHeader(printer);
			writeRows(printer, selectedOnly);
		} catch (IOException ex) {
			Logging.error(ex, "error exporting to csv file ", fileName);
			return false;
		}

		return true;
	}

	protected void writeHeader(CSVPrinter printer) throws IOException {
		List<String> headers = new ArrayList<>();
		for (int colI = 0; colI < theTable.getColumnCount(); colI++) {
			if (includeColumn(colI)) {
				headers.add(theTable.getColumnName(colI));
			}
		}
		printer.printRecord(headers);
	}

	protected void writeRows(CSVPrinter printer, boolean selectedOnly) throws IOException {
		for (int rowI = 0; rowI < theTable.getRowCount(); rowI++) {
			Logging.debug(this, "toCsv, handle row ", rowI, " selected ", theTable.isRowSelected(rowI),
					" selectedOnly ", selectedOnly);
			List<String> row = new ArrayList<>();
			if (selectedOnly && !theTable.isRowSelected(rowI)) {
				continue;
			}
			for (int colI = 0; colI < theTable.getColumnCount(); colI++) {
				if (includeColumn(colI) && theTable.getValueAt(rowI, colI) != null) {
					String val = "" + theTable.getValueAt(rowI, colI);
					val = removeStringDelimiter(val);
					val = removeSeparatorChar(val);
					row.add(val);
				}
			}
			if (!row.isEmpty()) {
				printer.printRecord(row);
			}
		}
	}

	private boolean includeColumn(int column) {
		Object identifier = theTable.getColumnModel().getColumn(column).getIdentifier();
		return !excludedColumnIdentifiers.contains(identifier.toString());
	}

	private static String removeStringDelimiter(Object value) {
		if (value == null) {
			return "";
		}

		return ((String) value).replace(STRING_DELIMITER, '\'');
	}

	private static String removeSeparatorChar(Object value) {
		if (value == null) {
			return "";
		}

		return ((String) value).replace(CSV_SEPARATOR, "\\" + CSV_SEPARATOR);
	}
}
