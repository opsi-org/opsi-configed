/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import java.awt.Image;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;
import javax.swing.JLabel;

import de.uib.configed.core.domain.serverdata.dataservice.ProductIconCache;
import de.uib.configed.gui.share.SwingUtils;
import de.uib.configed.share.logging.Logging;

class ProductIconLoader {
	static final int ICON_SIZE = 64;

	private final JLabel label;
	private final ProductIconCache icons;
	private long generation;

	ProductIconLoader(JLabel label, ProductIconCache icons) {
		this.label = label;
		this.icons = icons;
	}

	void load(String productId, String productVersion, String packageVersion) {
		clear();
		long requestGeneration = generation;
		long cacheGeneration = icons.generation();
		SwingUtils.runSwingWorker(() -> {
			return scaleIcon(icons.get(productId, productVersion, packageVersion), ICON_SIZE);
		}, (ImageIcon icon) -> {
			if (generation == requestGeneration && cacheGeneration == icons.generation() && icon != null) {
				label.setIcon(icon);
			}
		}, (Exception error) -> Logging.warning(this, error, "Could not load product icon for ", productId));
	}

	void clear() {
		generation++;
		label.setIcon(null);
	}

	static ImageIcon scaleIcon(BufferedImage image, int iconSize) {
		if (image == null) {
			return null;
		}
		double scale = Math.min(1.0,
				Math.min((double) iconSize / image.getWidth(), (double) iconSize / image.getHeight()));
		int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
		int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
		if (scale == 1.0) {
			return new ImageIcon(image);
		}
		Image scaled = image.getScaledInstance(width, height, Image.SCALE_SMOOTH);
		return new ImageIcon(new BaseMultiResolutionImage(scaled, image));
	}
}
