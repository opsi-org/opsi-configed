/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import de.uib.configed.gui.Globals;
import net.miginfocom.swing.MigLayout;

class ProductInfoPaneLayoutTest {
	private static JTextField createProductIdField() {
		return assertDoesNotThrow(() -> {
			Class<?> fieldClass = Class.forName(ProductInfoPane.class.getName() + "$ProductIdField");
			Constructor<?> constructor = fieldClass.getDeclaredConstructor();
			constructor.setAccessible(true);
			return (JTextField) constructor.newInstance();
		});
	}

	private static JPanel createProductHeader(JLabel icon, JTextField productId) {
		return assertDoesNotThrow(() -> {
			Method method = ProductInfoPane.class.getDeclaredMethod("createProductHeader", JLabel.class,
					JTextField.class);
			method.setAccessible(true);
			return (JPanel) method.invoke(null, icon, productId);
		});
	}

	@Test
	void reservesIconSpaceAndPlacesProductIdNextToIt() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JLabel icon = new JLabel();
			JTextField productId = createProductIdField();
			productId.setText("example-product");
			productId.setFont(productId.getFont().deriveFont(Font.BOLD));
			productId.setBorder(null);
			productId.setEditable(false);
			JPanel header = createProductHeader(icon, productId);
			Dimension preferredSize = header.getPreferredSize();
			assertTrue(preferredSize.height >= 64);
			header.setSize(400, preferredSize.height);

			header.doLayout();
			productId.getParent().doLayout();
			assertEquals(header.getWidth() - icon.getWidth(), productId.getWidth());
			Point originalPosition = SwingUtilities.convertPoint(productId, 0, 0, header);
			assertEquals(icon.getWidth(), originalPosition.x);
			assertEquals(0, originalPosition.y);
			assertEquals(0, assertDoesNotThrow(() -> productId.modelToView2D(0)).getX());

			icon.setIcon(new ImageIcon(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)));
			header.doLayout();
			productId.getParent().doLayout();
			assertEquals(preferredSize, header.getPreferredSize());
			assertEquals(originalPosition, SwingUtilities.convertPoint(productId, 0, 0, header));
			assertTrue(icon.getX() + icon.getWidth() <= SwingUtilities.convertPoint(productId, 0, 0, header).x);

			icon.setIcon(null);
			header.doLayout();
			productId.getParent().doLayout();
			assertEquals(preferredSize, header.getPreferredSize());
			assertEquals(originalPosition, SwingUtilities.convertPoint(productId, 0, 0, header));
		});
	}

	@Test
	void usesFullWidthAvailableBesideIcon() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JLabel icon = new JLabel();
			JTextField productId = createProductIdField();
			productId.setFont(productId.getFont().deriveFont(Font.BOLD));
			productId.setBorder(null);
			productId.setEditable(false);
			String id = "firefox-32deuenufranId";
			productId.setText(id);
			JPanel header = createProductHeader(icon, productId);
			JPanel descriptions = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow, 0:0]"));
			descriptions.add(header, "growx, gap top " + Globals.GAP_SIZE);

			int textWidth = productId.getFontMetrics(productId.getFont()).stringWidth(id);
			int iconWidth = icon.getPreferredSize().width;
			descriptions.setSize(iconWidth + textWidth + 4, 100);
			descriptions.doLayout();
			header.doLayout();
			productId.getParent().doLayout();

			assertEquals(descriptions.getWidth(), header.getWidth());
			assertEquals(header.getWidth() - iconWidth, productId.getWidth());
			assertTrue(productId.getWidth() >= textWidth);
			assertTrue(header.getWidth() - 2 * iconWidth < textWidth);
			assertEquals(id, productId.getText());
		});
	}

	@Test
	void keepsBeginningVisibleWithoutEllipses() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JLabel icon = new JLabel();
			JTextField productId = createProductIdField();
			productId.setFont(productId.getFont().deriveFont(Font.BOLD));
			productId.setBorder(null);
			productId.setEditable(false);
			JPanel header = createProductHeader(icon, productId);
			String id = "firefox-32deuenufranId";
			productId.setText("firefox-3264fra");
			header.setSize(400, 64);
			header.doLayout();
			productId.getParent().doLayout();
			productId.setText(id);

			assertTrue(productId.getWidth() >= productId.getFontMetrics(productId.getFont()).stringWidth(id));
			assertEquals(0, productId.getHorizontalVisibility().getValue());
			assertEquals(id, productId.getToolTipText());

			header.setSize(180, 64);
			header.doLayout();
			productId.getParent().doLayout();
			assertTrue(productId.getWidth() < productId.getFontMetrics(productId.getFont()).stringWidth(id));

			assertEquals(0, assertDoesNotThrow(() -> productId.modelToView2D(0)).getX());
			int scrollableWidth = productId.getHorizontalVisibility().getMaximum()
					- productId.getHorizontalVisibility().getExtent();
			assertTrue(scrollableWidth > 0);

			JTextField expected = new JTextField(id);
			expected.setHorizontalAlignment(SwingConstants.LEADING);
			expected.setFont(productId.getFont());
			expected.setBorder(null);
			expected.setEditable(false);
			expected.setForeground(productId.getForeground());
			expected.setBackground(productId.getBackground());
			expected.setSize(productId.getSize());
			expected.setCaretPosition(0);
			BufferedImage actualImage = new BufferedImage(productId.getWidth(), productId.getHeight(),
					BufferedImage.TYPE_INT_ARGB);
			BufferedImage expectedImage = new BufferedImage(productId.getWidth(), productId.getHeight(),
					BufferedImage.TYPE_INT_ARGB);
			Graphics actualGraphics = actualImage.getGraphics();
			Graphics expectedGraphics = expectedImage.getGraphics();
			productId.paint(actualGraphics);
			expected.paint(expectedGraphics);
			actualGraphics.dispose();
			expectedGraphics.dispose();
			for (int x = 0; x < actualImage.getWidth(); x++) {
				for (int y = 0; y < actualImage.getHeight(); y++) {
					assertEquals(expectedImage.getRGB(x, y), actualImage.getRGB(x, y));
				}
			}
			productId.selectAll();
			assertEquals(id, productId.getSelectedText());

			productId.setText("firefox-3264fra");
			assertEquals(0, productId.getCaretPosition());
			assertEquals("firefox-3264fra", productId.getToolTipText());
			productId.setText(id);
			header.setSize(400, 64);
			header.doLayout();
			productId.getParent().doLayout();
			assertTrue(productId.getWidth() >= productId.getFontMetrics(productId.getFont()).stringWidth(id));
			assertEquals(0, productId.getHorizontalVisibility().getValue());
			productId.setText("");
			assertNull(productId.getToolTipText());
		});
	}

	@Test
	void allowsScrollingAndRestoresBeginningOnResizeOrProductChange() throws Exception {
		JTextField[] field = new JTextField[1];
		JPanel[] header = new JPanel[1];
		String id = "firefox-32deuenufranId";
		SwingUtilities.invokeAndWait(() -> {
			field[0] = createProductIdField();
			field[0].setBorder(null);
			field[0].setEditable(false);
			field[0].setText(id);
			header[0] = createProductHeader(new JLabel(), field[0]);
			header[0].setSize(180, 64);
			header[0].doLayout();
			field[0].getParent().doLayout();
			assertDoesNotThrow(() -> field[0].modelToView2D(0));
		});
		SwingUtilities.invokeAndWait(() -> {
			int scrollableWidth = field[0].getHorizontalVisibility().getMaximum()
					- field[0].getHorizontalVisibility().getExtent();
			assertTrue(scrollableWidth > 0);
			field[0].select(2, 6);
			field[0].scrollRectToVisible(assertDoesNotThrow(() -> field[0].modelToView2D(id.length())).getBounds());
			assertTrue(field[0].getScrollOffset() > 0);
			header[0].setSize(170, 64);
			header[0].doLayout();
			field[0].getParent().doLayout();
		});
		SwingUtilities.invokeAndWait(() -> {
			assertEquals(0, field[0].getScrollOffset());
			assertEquals(0, assertDoesNotThrow(() -> field[0].modelToView2D(0)).getX());
			assertEquals(id.substring(2, 6), field[0].getSelectedText());
			int scrollableWidth = field[0].getHorizontalVisibility().getMaximum()
					- field[0].getHorizontalVisibility().getExtent();
			field[0].setScrollOffset(scrollableWidth);
			assertTrue(field[0].getScrollOffset() > 0);
			field[0].setText("another-long-product-identifier");
			assertEquals(0, field[0].getScrollOffset());
			assertEquals("another-long-product-identifier", field[0].getToolTipText());
		});
	}
}
