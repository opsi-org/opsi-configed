/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

class ProductInfoPaneLayoutTest {
	@Test
	void reservesIconSpaceAndKeepsProductIdCentered() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JLabel icon = new JLabel();
			JTextField productId = new JTextField("example-product");
			productId.setFont(productId.getFont().deriveFont(Font.BOLD));
			productId.setBorder(null);
			productId.setEditable(false);
			JPanel header = ProductInfoPane.createProductHeader(icon, productId);
			Dimension preferredSize = header.getPreferredSize();
			assertTrue(preferredSize.height >= 64);
			header.setSize(400, preferredSize.height);

			header.doLayout();
			productId.getParent().doLayout();
			assertEquals(productId.getPreferredSize().width, productId.getWidth());
			Point originalPosition = SwingUtilities.convertPoint(productId, 0, 0, header);
			assertTrue(Math.abs(2 * originalPosition.x + productId.getWidth() - header.getWidth()) <= 1);
			assertEquals(0, originalPosition.y);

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
}
