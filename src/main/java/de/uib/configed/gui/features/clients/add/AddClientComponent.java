/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.clients.add;

import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.UIManager;
import javax.swing.filechooser.FileSystemView;

import com.formdev.flatlaf.extras.components.FlatTextField;
import com.formdev.flatlaf.util.SystemFileChooser;
import com.formdev.flatlaf.util.SystemFileChooser.FileNameExtensionFilter;

import de.uib.configed.core.domain.serverdata.OpsiModule;
import de.uib.configed.core.domain.serverdata.OpsiServiceNOMPersistenceController;
import de.uib.configed.core.domain.serverdata.PersistenceControllerFactory;
import de.uib.configed.gui.AbstractTeaComponent;
import de.uib.configed.gui.Configed;
import de.uib.configed.gui.ConfigedMain;
import de.uib.configed.gui.Globals;
import de.uib.configed.gui.ListSelectionDialog;
import de.uib.configed.gui.ServerActionManager;
import de.uib.configed.gui.features.csv.CSVImportDataDialog;
import de.uib.configed.gui.features.csv.CSVImportDataModifier;
import de.uib.configed.gui.features.csv.CSVTemplateCreatorDialog;
import de.uib.configed.gui.share.DialogUtils;
import de.uib.configed.gui.share.SwingUtils;
import de.uib.configed.gui.share.icons.Icons;
import de.uib.configed.gui.share.swing.CheckedDocument;
import de.uib.configed.gui.share.swing.SeparatedDocument;
import de.uib.configed.share.Utils;
import de.uib.configed.share.logging.Logging;
import net.miginfocom.swing.MigLayout;

public final class AddClientComponent extends AbstractTeaComponent<AddClientModel, AddClientMsg, AddClientEffect> {
	private static final OpsiServiceNOMPersistenceController persistenceController = PersistenceControllerFactory
			.getPersistenceController();

	private JComboBox<String> jComboDomain;
	private JComboBox<String> jComboDepots;
	private FlatTextField jTextGroupSelection;
	private JComboBox<String> jComboNetboot;
	private JCheckBox jCheckWan;
	private JCheckBox jCheckSmartCache;
	private JCheckBox jCheckShutdownInstall;

	private ListSelectionDialog groupsSelectionDialog;

	private JDialog dialog;

	public AddClientComponent() {
		super();
	}

	public AddClientComponent(AddClientModel model) {
		super(model);
	}

	@Override
	protected AddClientModel initModel() {
		return AddClientModel.builder().build();
	}

	@Override
	protected UpdateResult<AddClientModel, AddClientEffect> updateModel(AddClientMsg msg, AddClientModel model) {
		return AddClientUpdate.update(msg, model);
	}

	@Override
	protected JComponent renderView(AddClientModel model, Consumer<AddClientMsg> dispatch) {
		Logging.info(this, "initializing new client component");

		JButton buttonCreate = new JButton(Configed.getResourceValue("NewClientDialog.buttonCreate"));
		buttonCreate.addActionListener(actionEvent -> dispatch(new AddClientMsg.ActionMsg.CreateClient()));

		JScrollPane scrollPane = new JScrollPane(createPanel(dispatch));
		scrollPane.setBorder(BorderFactory.createEmptyBorder());
		JOptionPane optionPane = new JOptionPane(scrollPane, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION,
				null, new Object[] { buttonCreate, Configed.getResourceValue("buttonClose") });
		DialogUtils.enableDialogResizing(optionPane);

		dialog = optionPane.createDialog(ConfigedMain.getMainFrame(),
				Configed.getResourceValue("NewClientDialog.title"));
		dialog.setMinimumSize(new Dimension());
		dialog.setModal(false);
		dialog.pack();

		return optionPane;
	}

	@Override
	protected void refreshView() {
		if (jCheckWan != null) {
			jCheckWan.setEnabled(model.isWanEnabled());
			jCheckWan.setSelected(model.isWanSelected());
			jCheckWan.setText(model.isWanEnabled() ? Configed.getResourceValue("NewClientDialog.wanConfig")
					: Configed.getResourceValue("NewClientDialog.wan_not_activated"));
		}
		if (jCheckSmartCache != null) {
			jCheckSmartCache.setEnabled(model.isWanEnabled());
			jCheckSmartCache.setSelected(model.isSmartCacheSelected());
			jCheckSmartCache.setText(model.isWanEnabled() ? Configed.getResourceValue("NewClientDialog.smartCache")
					: Configed.getResourceValue("NewClientDialog.smartCache_not_activated"));
		}
		if (jCheckShutdownInstall != null) {
			jCheckShutdownInstall.setSelected(model.isShutdownInstallSelected());
		}

		if (jComboDomain != null && !model.getDomains().isEmpty()) {
			jComboDomain.setModel(new DefaultComboBoxModel<>(model.getDomains().toArray(new String[0])));
			jComboDomain.setSelectedItem(model.getSelectedDomain());
		}
		if (jComboDepots != null && !model.getDepots().isEmpty()) {
			jComboDepots.setModel(new DefaultComboBoxModel<>(model.getDepots().toArray(new String[0])));
			jComboDepots.setSelectedItem(model.getSelectedDepot());
		}
		if (jComboNetboot != null) {
			jComboNetboot.setModel(new DefaultComboBoxModel<>(model.getNetbootProducts().toArray(new String[0])));
			jComboNetboot.setSelectedItem(model.getSelectedNetbootProduct());
		}
	}

	@Override
	protected void handleEffect(AddClientEffect effect) {
		switch (effect) {
		case AddClientEffect.UIEffect e -> handleUIEffect(e);
		case AddClientEffect.ServiceEffect s -> handleServiceEffect(s);
		}
	}

	private void handleUIEffect(AddClientEffect.UIEffect effect) {
		switch (effect) {
		case AddClientEffect.UIEffect.ShowOverwriteHostDialog(String opsiHostKey) -> handleShowOverwriteHostDialogEffect(
				opsiHostKey);
		case AddClientEffect.UIEffect.ShowOverwriteDepotDialog(String opsiHostKey) -> handleShowOverwriteDepotDialogEffect(
				opsiHostKey);
		case AddClientEffect.UIEffect.ShowNetbiosConfirmDialog _ -> handleShowNetbiosConfirmDialogEffect();
		case AddClientEffect.UIEffect.OpenCSVImportDialog _ -> importCSV();
		case AddClientEffect.UIEffect.OpenGroupSelectionDialog _ -> displayGroupSelectionDialog();
		case AddClientEffect.UIEffect.ShowErrorMessage e -> JOptionPane.showMessageDialog(dialog, e.message(),
				e.title(), JOptionPane.ERROR_MESSAGE);
		}
	}

	private void handleShowOverwriteHostDialogEffect(String opsiHostKey) {
		StringBuilder message = new StringBuilder();
		message.append(Configed.getResourceValue("NewClientDialog.OverwriteExistingHost.Message0"));
		message.append(" \"");
		message.append(opsiHostKey);
		message.append("\" \n");
		message.append(Configed.getResourceValue("NewClientDialog.OverwriteExistingHost.Message1"));
		int answer = JOptionPane.showConfirmDialog(dialog, message.toString(),
				Configed.getResourceValue("NewClientDialog.OverwriteExistingHost.Question"), JOptionPane.YES_NO_OPTION);
		dispatch(new AddClientMsg.ActionMsg.CSVImported(model.getRowsToImport(), answer == JOptionPane.YES_OPTION));
	}

	private void handleShowOverwriteDepotDialogEffect(String opsiHostKey) {
		JOptionPane.showMessageDialog(dialog,
				String.format(Configed.getResourceValue("NewClientDialog.OverwriteDepot.Message"), opsiHostKey),
				Configed.getResourceValue("NewClientDialog.OverwriteDepot.Title"), JOptionPane.ERROR_MESSAGE);
	}

	private void handleShowNetbiosConfirmDialogEffect() {
		int answer = JOptionPane.showConfirmDialog(dialog,
				Configed.getResourceValue("NewClientDialog.IgnoreNetbiosRequirement.Message"),
				Configed.getResourceValue("NewClientDialog.IgnoreNetbiosRequirement.Question"),
				JOptionPane.YES_NO_OPTION);
		dispatch(new AddClientMsg.ActionMsg.CSVImported(model.getRowsToImport(), answer == JOptionPane.YES_OPTION));
	}

	private void handleServiceEffect(AddClientEffect.ServiceEffect effect) {
		switch (effect) {
		case AddClientEffect.ServiceEffect.LoadInitialData _ -> loadInitialData();
		case AddClientEffect.ServiceEffect.CreateClients(List<Map<String, Object>> rows) -> ServerActionManager
				.createClients(rows);
		}
	}

	public void show() {
		dialog.setLocationRelativeTo(ConfigedMain.getMainFrame());
		dialog.setVisible(true);
		dialog.pack();
	}

	private JPanel createPanel(Consumer<AddClientMsg> dispatch) {
		JLabel jLabelHostname = SwingUtils.createBoldLabel("NewClientDialog.hostname");

		JTextField jTextHostname = new JTextField(new CheckedDocument(
				new char[] { '-', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f', 'g',
						'h', 'i', 'j', 'k', 'l', 'm', 'n', 'o', 'p', 'q', 'r', 's', 't', 'u', 'v', 'w', 'x', 'y', 'z' },
				-1), "", 17);
		jTextHostname.setToolTipText(Configed.getResourceValue("NewClientDialog.hostnameRules"));
		jTextHostname.getDocument().addDocumentListener(SwingUtils.onDocumentChange(
				() -> dispatch.accept(new AddClientMsg.FieldChangeMsg.ChangeHostname(jTextHostname.getText()))));

		JLabel jLabelDomainname = SwingUtils.createBoldLabel("NewClientDialog.domain");

		jComboDomain = new JComboBox<>();
		jComboDomain.setEditable(true);
		jComboDomain.addActionListener(a -> dispatch
				.accept(new AddClientMsg.FieldChangeMsg.ChangeDomain((String) jComboDomain.getSelectedItem())));

		JLabel jLabelDescription = SwingUtils.createBoldLabel("description");

		JTextField jTextDescription = new JTextField();
		jTextDescription.getDocument().addDocumentListener(SwingUtils.onDocumentChange(
				() -> dispatch.accept(new AddClientMsg.FieldChangeMsg.ChangeDescription(jTextDescription.getText()))));

		JLabel jLabelInventoryNumber = SwingUtils.createBoldLabel("NewClientDialog.inventorynumber");

		JTextField jTextInventoryNumber = new JTextField();
		jTextInventoryNumber.getDocument().addDocumentListener(SwingUtils.onDocumentChange(() -> dispatch
				.accept(new AddClientMsg.FieldChangeMsg.ChangeInventory(jTextInventoryNumber.getText()))));

		JLabel jLabelDepot = SwingUtils.createBoldLabel("NewClientDialog.belongsToDepot");

		jComboDepots = new JComboBox<>();
		jComboDepots.addActionListener(a -> dispatch
				.accept(new AddClientMsg.FieldChangeMsg.ChangeDepot((String) jComboDepots.getSelectedItem())));

		JLabel labelGroupSelection = SwingUtils.createBoldLabel("NewClientDialog.assignToGroups");

		JButton buttonGroupSelection = new JButton(Icons.getIntellijIcon("edit"));
		buttonGroupSelection.addActionListener(e -> dispatch.accept(new AddClientMsg.UIMsg.OpenGroupSelectionDialog()));
		jTextGroupSelection = new FlatTextField();
		jTextGroupSelection.setEditable(false);
		jTextGroupSelection.setBackground(UIManager.getColor("TextField.background"));
		jTextGroupSelection.setCaretColor(UIManager.getColor("TextField.background"));
		jTextGroupSelection.setTrailingComponent(buttonGroupSelection);

		jTextGroupSelection.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent event) {
				dispatch.accept(new AddClientMsg.UIMsg.OpenGroupSelectionDialog());
			}
		});

		JLabel jLabelNotes = SwingUtils.createBoldLabel("NewClientDialog.notes");

		JTextArea jTextNotes = new JTextArea();
		jTextNotes.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
		jTextNotes.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		jTextNotes.getDocument().addDocumentListener(SwingUtils.onDocumentChange(
				() -> dispatch.accept(new AddClientMsg.FieldChangeMsg.ChangeNotes(jTextNotes.getText().trim()))));
		jTextNotes.setLineWrap(true);
		jTextNotes.setWrapStyleWord(true);

		JScrollPane jTextNotesScrollPane = new JScrollPane(jTextNotes);
		jTextNotesScrollPane.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
		jTextNotesScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

		JLabel jLabelSystemUUID = SwingUtils.createBoldLabel("NewClientDialog.SystemUUID");

		JTextField systemUUIDField = new JTextField(new SeparatedDocument(
				new char[] { '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f', '-' }, 36,
				Character.MIN_VALUE, 36, true), "", 36);
		systemUUIDField.getDocument().addDocumentListener(SwingUtils.onDocumentChange(
				() -> dispatch.accept(new AddClientMsg.FieldChangeMsg.ChangeSystemUUID(systemUUIDField.getText()))));

		JLabel jLabelMacAddress = SwingUtils.createBoldLabel("NewClientDialog.HardwareAddress");
		jLabelMacAddress.setIcon(Icons.getIntellijIcon("info"));
		jLabelMacAddress.setToolTipText(Configed.getResourceValue("NewClientDialog.infoMac"));

		JTextField macAddressField = new JTextField(new SeparatedDocument(
				new char[] { '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f' }, 12, ':',
				2, true), "", 17);
		macAddressField.getDocument().addDocumentListener(SwingUtils.onDocumentChange(
				() -> dispatch.accept(new AddClientMsg.FieldChangeMsg.ChangeMAC(macAddressField.getText()))));

		JLabel jLabelIpAddress = SwingUtils.createBoldLabel("ipAddress");
		jLabelIpAddress.setIcon(Icons.getIntellijIcon("info"));
		jLabelIpAddress.setToolTipText(Configed.getResourceValue("NewClientDialog.infoIpAddress"));

		JTextField ipAddressField = new JTextField(new SeparatedDocument(
				new char[] { '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '.', 'a', 'b', 'c', 'd', 'e', 'f', ':' },
				28, Character.MIN_VALUE, 4, false), "", 24);
		ipAddressField.getDocument().addDocumentListener(SwingUtils.onDocumentChange(
				() -> dispatch.accept(new AddClientMsg.FieldChangeMsg.ChangeIP(ipAddressField.getText()))));

		jCheckShutdownInstall = new JCheckBox(Configed.getResourceValue("NewClientDialog.installByShutdown"));
		jCheckShutdownInstall.addActionListener(a -> dispatch
				.accept(new AddClientMsg.FieldChangeMsg.ToggleShutdownInstall(jCheckShutdownInstall.isSelected())));

		jCheckWan = new JCheckBox(Configed.getResourceValue("NewClientDialog.wanConfig"));
		jCheckWan.addActionListener(
				a -> dispatch.accept(new AddClientMsg.FieldChangeMsg.ToggleWanSelected(jCheckWan.isSelected())));

		jCheckSmartCache = new JCheckBox(Configed.getResourceValue("NewClientDialog.smartCache"));
		jCheckSmartCache.addActionListener(a -> dispatch
				.accept(new AddClientMsg.FieldChangeMsg.ToggleSmartCacheSelected(jCheckSmartCache.isSelected())));

		jComboDepots = new JComboBox<>();
		jComboDepots.addActionListener(a -> dispatch
				.accept(new AddClientMsg.FieldChangeMsg.ChangeDepot((String) jComboDepots.getSelectedItem())));

		JLabel jLabelNetboot = SwingUtils.createBoldLabel("NewClientDialog.netbootProduct");
		jComboNetboot = new JComboBox<>();
		jComboNetboot.addActionListener(a -> dispatch
				.accept(new AddClientMsg.FieldChangeMsg.ChangeNetboot((String) jComboNetboot.getSelectedItem())));

		JPanel northPanel = createNorthPanel(dispatch);

		JPanel panel = new JPanel(new MigLayout("wrap 1, insets 0", "[grow, fill]0", "[]0"));

		panel.add(northPanel, "growx 0, alignx left, wrap " + Globals.GAP_SIZE);
		addPair(panel, jLabelHostname, jTextHostname);
		addPair(panel, jLabelDomainname, jComboDomain);
		addPair(panel, jLabelDescription, jTextDescription);
		addPair(panel, jLabelInventoryNumber, jTextInventoryNumber);
		addPair(panel, jLabelNotes, jTextNotesScrollPane, "grow, pushy, hmin 100");
		addPair(panel, jLabelSystemUUID, systemUUIDField);
		addPair(panel, jLabelMacAddress, macAddressField);
		addPair(panel, jLabelIpAddress, ipAddressField);
		addPair(panel, jCheckShutdownInstall, jCheckWan, false);
		panel.add(jCheckSmartCache, "wrap " + Globals.GAP_SIZE);
		addPair(panel, jLabelDepot, jComboDepots);
		addPair(panel, labelGroupSelection, jTextGroupSelection);
		addPair(panel, jLabelNetboot, jComboNetboot, false);

		return panel;
	}

	private static void addPair(JPanel panel, JComponent comp1, JComponent comp2) {
		addPair(panel, comp1, comp2, true, null);
	}

	private static void addPair(JPanel panel, JComponent comp1, JComponent comp2, String extraConstraints) {
		addPair(panel, comp1, comp2, true, extraConstraints);
	}

	private static void addPair(JPanel panel, JComponent comp1, JComponent comp2, boolean addGap) {
		addPair(panel, comp1, comp2, addGap, null);
	}

	private static void addPair(JPanel panel, JComponent comp1, JComponent comp2, boolean addGap,
			String extraConstraints) {
		panel.add(comp1);
		if (extraConstraints != null) {
			panel.add(comp2, extraConstraints);
		} else if (addGap) {
			panel.add(comp2, "wrap " + Globals.GAP_SIZE);
		} else {
			panel.add(comp2);
		}
	}

	private JPanel createNorthPanel(Consumer<AddClientMsg> dispatch) {
		JLabel jCSVTemplateLabel = new JLabel(Configed.getResourceValue("NewClientDialog.csvTemplateLabel"));
		JButton jCSVTemplateButton = new JButton(Icons.getIntellijIcon("add"));
		jCSVTemplateButton.addActionListener(e -> CSVTemplateCreatorDialog.displayCSVTemplateDialog(dialog));

		JLabel jImportLabel = new JLabel(Configed.getResourceValue("NewClientDialog.importLabel"));
		JButton jImportButton = new JButton(Icons.getIntellijIcon("open"));
		jImportButton
				.addActionListener(actionEvent -> dispatch.accept(new AddClientMsg.ActionMsg.CSVImportRequested()));

		JPanel northPanel = new JPanel(new MigLayout("insets " + Globals.MIN_GAP_SIZE, "[right]unrel[]", "[]rel[]"));
		northPanel.setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));

		northPanel.add(jCSVTemplateLabel);
		northPanel.add(jCSVTemplateButton, "wrap");

		northPanel.add(jImportLabel);
		northPanel.add(jImportButton);

		return northPanel;
	}

	private void displayGroupSelectionDialog() {
		if (groupsSelectionDialog == null) {
			groupsSelectionDialog = new ListSelectionDialog(dialog,
					Configed.getResourceValue("NewClientDialog.groupSelectionDialog.title"));
		}
		List<String> currentSelection = groupsSelectionDialog.getSelectedValues();

		List<String> groupIds = PersistenceControllerFactory.getPersistenceController().getDataServices().group
				.getHostGroupIds();
		Set<String> permittedGroupIds = PersistenceControllerFactory.getPersistenceController()
				.getDataServices().userRoles.getHostGroupsPermitted();
		if (permittedGroupIds != null) {
			groupIds.retainAll(permittedGroupIds);
		}
		groupsSelectionDialog.setListData(groupIds);
		groupsSelectionDialog.setPreviousSelectionValues(currentSelection);
		groupsSelectionDialog.show();

		if (groupsSelectionDialog.wasAccepted()) {
			jTextGroupSelection.setText(Utils.getListStringRepresentation(groupsSelectionDialog.getSelectedValues()));
			dispatch(new AddClientMsg.FieldChangeMsg.ChangeGroups(groupsSelectionDialog.getSelectedValues()));
		}
	}

	private void importCSV() {
		SystemFileChooser fileChooser = new SystemFileChooser(FileSystemView.getFileSystemView().getHomeDirectory());
		fileChooser.setFileHidingEnabled(false);
		fileChooser.setFileFilter(new FileNameExtensionFilter("CSV (.csv)", "csv"));
		fileChooser.setAcceptAllFileFilterUsed(false);

		if (fileChooser.showOpenDialog(dialog) == SystemFileChooser.APPROVE_OPTION) {
			String csvFile = fileChooser.getSelectedFile().getAbsolutePath();
			if (!csvFile.endsWith(".csv")) {
				csvFile = csvFile.concat(".csv");
			}
			CSVImportDataDialog csvImportDataDialog = CSVImportDataDialog.createCSVImportDataDialog(dialog, csvFile);

			if (csvImportDataDialog == null) {
				return;
			}

			if (csvImportDataDialog.show()) {
				CSVImportDataModifier modifier = csvImportDataDialog.getModifier();
				List<Map<String, Object>> rows = modifier.getRowsAsListOfMaps();
				dispatch(new AddClientMsg.ActionMsg.CSVImported(rows, false));
			}
		}
	}

	private void loadInitialData() {
		List<String> domains = persistenceController.getDataServices().config.getDomains();
		List<String> depots = persistenceController.getDataServices().hostInfoCollections.getDepotNamesList().stream()
				.filter(depot -> persistenceController.getDataServices().userRoles.hasDepotPermission(depot)).toList();
		List<String> netboots = new ArrayList<>();
		netboots.add(null);
		netboots.addAll(persistenceController.getDataServices().product.getAllNetbootProductNames());
		List<String> hostnames = persistenceController.getDataServices().hostInfoCollections.getOpsiHostNames();

		boolean isWanActive = persistenceController.getDataServices().module.isOpsiModuleActive(OpsiModule.VPN);
		boolean defaultWanSelected = persistenceController.getDataServices().config.isWanConfiguredOnConfigserver();
		boolean defaultShutdown = persistenceController.getDataServices().config
				.isInstallByShutdownConfiguredOnConfigserver();

		dispatch(new AddClientMsg.ActionMsg.InitialDataLoaded(domains, depots, netboots, hostnames, isWanActive,
				defaultWanSelected, defaultShutdown));
	}
}
