/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;

import de.uib.configed.core.domain.serverdata.OpsiServiceNOMPersistenceController;
import de.uib.configed.core.domain.serverdata.PersistenceControllerFactory;
import de.uib.configed.gui.Configed;
import de.uib.configed.gui.Globals;
import de.uib.configed.gui.features.productpage.PanelProductSettings.ProductSettingsType;
import de.uib.configed.gui.share.icons.Icons;
import de.uib.configed.gui.type.OpsiPackage;
import de.uib.configed.gui.type.OpsiProductInfo;
import de.uib.configed.share.SplitPaneStateManager;
import de.uib.configed.share.logging.Logging;
import net.miginfocom.swing.MigLayout;

public class ProductInfoPane extends JSplitPane {
	private static final int START_DIVIDER_LOCATION = 260;

	private JTextField jLabelProductID;
	private JLabel productIconLabel;
	private ProductIconLoader productIconLoader;
	private JTextField jLabelProductVersion;
	private JLabel jLabelLabelProductVersion;
	private JLabel jLabelProductName;

	private JLabel dependenciesTextLabel;
	private JToggleButton dependenciesActivateButton;
	private JLabel depotForDependenciesLabel;
	private PanelProductDependencies panelProductDependencies;

	private AbstractPanelEditProperties panelEditProperties;
	private JToggleButton propertiesActivateButton;

	private JSplitPane productSplitPane;
	private TextMarkdownPane jTextAreaProductAdvice;

	private TextMarkdownPane jTextAreaProductInfo;

	private OpsiServiceNOMPersistenceController persistenceController = PersistenceControllerFactory
			.getPersistenceController();

	private ProductSettingsType type;

	/** Creates new ProductInfoPane */
	public ProductInfoPane(AbstractPanelEditProperties panelEditProperties, ProductSettingsType type) {
		super(JSplitPane.VERTICAL_SPLIT);
		this.type = type;
		this.panelEditProperties = panelEditProperties;
		initComponents();
		setupLayout();
	}

	private void initComponents() {
		jLabelProductName = new JLabel();
		jLabelProductID = new ProductIdField();
		productIconLabel = new JLabel();
		productIconLoader = new ProductIconLoader(productIconLabel,
				persistenceController.getDataServices().product.getProductIconCache());
		jLabelProductVersion = new JTextField();
		jLabelLabelProductVersion = new JLabel(Configed.getResourceValue("ProductInfoPane.jLabelProductVersion"));

		jTextAreaProductInfo = new TextMarkdownPane();

		jTextAreaProductAdvice = new TextMarkdownPane();

		dependenciesTextLabel = new JLabel(Configed.getResourceValue("ProductInfoPane.dependenciesTextLabel"));
		dependenciesTextLabel.setMinimumSize(new Dimension());
		depotForDependenciesLabel = new JLabel();
		panelProductDependencies = new PanelProductDependencies(depotForDependenciesLabel);

		// do this so that you can mark and copy content of the label
		jLabelProductID.setFont(jLabelProductID.getFont().deriveFont(Font.BOLD));

		jLabelProductID.setBorder(null);
		jLabelProductID.setEditable(false);

		// do this so that you can mark and copy content of the label
		jLabelProductVersion.setBorder(null);
		jLabelProductVersion.setEditable(false);

		JScrollPane jScrollPaneProductInfo = new JScrollPane();
		jScrollPaneProductInfo.setViewportView(jTextAreaProductInfo);
		jScrollPaneProductInfo.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		jScrollPaneProductInfo.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);

		JScrollPane jScrollPaneProductAdvice = new JScrollPane();
		jScrollPaneProductAdvice.setViewportView(jTextAreaProductAdvice);
		jScrollPaneProductAdvice.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		jScrollPaneProductAdvice.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);

		productSplitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, jScrollPaneProductInfo, jScrollPaneProductAdvice);
		productSplitPane.setResizeWeight(0.5);

		SplitPaneStateManager.registerSplitPane(productSplitPane, getSplitPaneKey(true));

		dependenciesActivateButton = new JToggleButton(Icons.getIntellijIcon("arrowRight"));
		dependenciesActivateButton.setSelectedIcon(Icons.getIntellijIcon("arrowDown"));
		dependenciesActivateButton.addActionListener(event -> toggleDependenciesActive());
		dependenciesActivateButton.setFocusable(false);
		panelProductDependencies.setVisible(false);

		propertiesActivateButton = new JToggleButton(Icons.getIntellijIcon("arrowRight"), true);
		propertiesActivateButton.setSelectedIcon(Icons.getIntellijIcon("arrowDown"));
		propertiesActivateButton.addActionListener(event -> togglePropertiesActive());
		propertiesActivateButton.setFocusable(false);
	}

	private String getSplitPaneKey(boolean isAdvice) {
		String key;
		if (type == ProductSettingsType.LOCALBOOT_PRODUCT_SETTINGS) {
			key = SplitPaneStateManager.LOCALBOOT_PRODUCT_INFO_SPLIT;
		} else if (type == ProductSettingsType.NETBOOT_PRODUCT_SETTINGS) {
			key = SplitPaneStateManager.NETBOOT_PRODUCT_INFO_SPLIT;
		} else {
			key = SplitPaneStateManager.DEPOT_PRODUCT_INFO_SPLIT;
		}

		return isAdvice ? (key + ".info_advice") : key;
	}

	private void setupLayout() {
		setupTopComponent();
		setupBottomComponent();

		// Make it possible to close the info pane
		setMinimumSize(new Dimension());

		SplitPaneStateManager.registerSplitPane(this, getSplitPaneKey(false), START_DIVIDER_LOCATION);
	}

	private void setupTopComponent() {
		JPanel productDescriptionsPanel = new JPanel();
		productDescriptionsPanel.setLayout(new MigLayout("insets 0, fillx, wrap 1", "[grow, 0:0]",
				"[center]" + Globals.GAP_SIZE + "[]0[]" + Globals.GAP_SIZE + "[grow]"));

		productDescriptionsPanel.add(createProductHeader(productIconLabel, jLabelProductID),
				"growx, gap top " + Globals.GAP_SIZE);

		productDescriptionsPanel.add(jLabelProductName,
				"h " + Globals.DEFAULT_JLABEL_HEIGHT + "!, gap left " + Globals.GAP_SIZE + ", align left");

		productDescriptionsPanel.add(jLabelLabelProductVersion, "split 2, gap left " + Globals.GAP_SIZE);
		productDescriptionsPanel.add(jLabelProductVersion, "align left, growx");

		productDescriptionsPanel.add(productSplitPane, "grow, push, hmin 0");

		setTopComponent(productDescriptionsPanel);
	}

	private static JPanel createProductHeader(JLabel productIconLabel, JTextField productId) {
		JPanel productHeader = new JPanel(new BorderLayout());
		Dimension iconArea = new Dimension(ProductIconLoader.ICON_SIZE + 2 * Globals.GAP_SIZE,
				ProductIconLoader.ICON_SIZE);
		productIconLabel.setPreferredSize(iconArea);
		productIconLabel.setMinimumSize(iconArea);
		productIconLabel.setHorizontalAlignment(SwingConstants.CENTER);
		productHeader.add(productIconLabel, BorderLayout.LINE_START);
		productId.setHorizontalAlignment(SwingConstants.LEADING);
		JPanel productIdPanel = new JPanel(new GridBagLayout());
		GridBagConstraints constraints = new GridBagConstraints();
		constraints.weightx = 1;
		constraints.weighty = 1;
		constraints.fill = GridBagConstraints.HORIZONTAL;
		constraints.anchor = GridBagConstraints.NORTH;
		productIdPanel.add(productId, constraints);
		productHeader.add(productIdPanel, BorderLayout.CENTER);
		return productHeader;
	}

	private static class ProductIdField extends JTextField {
		@SuppressWarnings("java:S1699")
		public ProductIdField() {
			addComponentListener(new ComponentAdapter() {
				@Override
				public void componentResized(ComponentEvent event) {
					setScrollOffset(0);
				}
			});
		}

		@Override
		public void setText(String text) {
			super.setText(text);
			setCaretPosition(0);
			setScrollOffset(0);
			setToolTipText(text == null || text.isEmpty() ? null : text);
		}
	}

	private void setupBottomComponent() {
		JPanel bottomComponent = new JPanel();
		bottomComponent.setLayout(new MigLayout("insets 0, fillx, wrap 1", "[grow, 0:0]", "[]0[]0[]0[]"));

		bottomComponent.add(dependenciesActivateButton, "split 3, gapleft " + Globals.GAP_SIZE);
		bottomComponent.add(dependenciesTextLabel, "gapright push");
		bottomComponent.add(depotForDependenciesLabel, "alignx right, gapright " + Globals.MIN_GAP_SIZE + ", wrap");

		bottomComponent.add(panelProductDependencies, "hidemode 3, grow, pushy 50, sgy vshare, hmin 0, gaptop "
				+ Globals.MIN_GAP_SIZE + ", gapbottom " + Globals.MIN_GAP_SIZE);

		bottomComponent.add(propertiesActivateButton, "split 2, gapleft " + Globals.GAP_SIZE);
		bottomComponent.add(panelEditProperties.getTitlePanel(), "growx, wrap");

		bottomComponent.add(panelEditProperties,
				"hidemode 3, grow, pushy 50, sgy vshare, hmin 0, gaptop " + Globals.MIN_GAP_SIZE);

		setBottomComponent(bottomComponent);
	}

	private void toggleDependenciesActive() {
		panelProductDependencies.setVisible(dependenciesActivateButton.isSelected());
	}

	private void togglePropertiesActive() {
		panelEditProperties.setVisible(propertiesActivateButton.isSelected());
		panelEditProperties.setTitlePanelActivated(propertiesActivateButton.isSelected());
	}

	private static String fillEmpty(String content) {
		if (content == null || content.isEmpty() || "-".equals(content)) {
			return " ";
		}

		return content;
	}

	public PanelProductDependencies getPanelProductDependencies() {
		return panelProductDependencies;
	}

	public void setProductAdvice(String s) {
		jTextAreaProductAdvice.setText(s);
		SplitPaneStateManager.restoreDividerLocation(productSplitPane, getSplitPaneKey(true));
	}

	public void setProductInfo(String s) {
		jTextAreaProductInfo.setText(s);
		SplitPaneStateManager.restoreDividerLocation(productSplitPane, getSplitPaneKey(true));
	}

	public void setProductId(String s) {
		jLabelProductID.setText(s);
	}

	public void setProductIcon(String productId, String productVersion, String packageVersion) {
		productIconLoader.load(productId, productVersion, packageVersion);
	}

	public void setProductVersion(String s) {
		jLabelProductVersion.setText(fillEmpty(s));
	}

	public void setProductName(String s) {
		jLabelProductName.setText(s);
	}

	public void setEditValues(String productId, String productVersion, String packageVersion, String depotId) {
		setProductId(productId);
		setProductIcon(productId, productVersion, packageVersion);
		setProductVersion(productVersion + "-" + packageVersion);

		String versionInfo = OpsiPackage.produceVersionInfo(productVersion, packageVersion);
		OpsiProductInfo info = persistenceController.getDataServices().product.getProduct2VersionInfo2InfosPD()
				.get(productId).get(versionInfo);
		Logging.info(this, "got product infos  productId, versionInfo:  ", productId, ", ", versionInfo, ": ", info);

		setProductName(info.getProductName());
		setProductInfo(info.getDescription());
		setProductAdvice(info.getAdvice());

		panelProductDependencies.setEditValues(productId, depotId);
	}

	public void clearEditing() {
		productIconLoader.clear();
		setProductId("");
		setProductVersion("");

		setProductName("");
		setProductInfo("");
		setProductAdvice("");
		panelProductDependencies.setEditValues("", "");
	}
}
