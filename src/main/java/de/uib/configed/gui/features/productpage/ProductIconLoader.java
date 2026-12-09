/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;

import de.uib.configed.gui.share.SwingUtils;
import de.uib.configed.share.logging.Logging;

class ProductIconLoader {
	static final int ICON_SIZE = 64;

	private final JLabel label;
	private final Function<String, List<Map<String, Object>>> fetchIcons;
	private long generation;

	ProductIconLoader(JLabel label, Function<String, List<Map<String, Object>>> fetchIcons) {
		this.label = label;
		this.fetchIcons = fetchIcons;
	}

	void load(String productId, String productVersion, String packageVersion) {
		clear();
		long requestGeneration = generation;
		SwingUtils.runSwingWorker(() -> {
			try {
				return decodeIcon(fetchIcons.apply(productId), productId, productVersion, packageVersion);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}, (ImageIcon icon) -> {
			if (generation == requestGeneration && icon != null) {
				label.setIcon(icon);
			}
		}, (Exception error) -> Logging.warning(this, error, "Could not load product icon for ", productId));
	}

	void clear() {
		generation++;
		label.setIcon(null);
	}

	static ImageIcon decodeIcon(List<Map<String, Object>> icons, String productId, String productVersion,
			String packageVersion) throws IOException {
		return decodeIcon(icons, productId, productVersion, packageVersion, ICON_SIZE);
	}

	static ImageIcon decodeIcon(List<Map<String, Object>> icons, String productId, String productVersion,
			String packageVersion, int iconSize) throws IOException {
		for (Map<String, Object> icon : icons) {
			if (!Objects.equals(productId, icon.get("productId"))
					|| !Objects.equals(productVersion, icon.get("productVersion"))
					|| !Objects.equals(packageVersion, icon.get("packageVersion"))
					|| !"default".equals(icon.get("variant")) || !"image/png".equals(icon.get("mediaType"))) {
				continue;
			}

			Object data = icon.get("data");
			byte[] bytes;
			if (data instanceof String encoded) {
				try {
					bytes = Base64.getDecoder().decode(encoded);
				} catch (IllegalArgumentException e) {
					throw new IOException("Invalid Base64 product icon data", e);
				}
			} else if (data instanceof byte[] binary) {
				bytes = binary;
			} else {
				throw new IOException("Missing or invalid product icon data");
			}
			BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
			if (image == null) {
				throw new IOException("Invalid product icon image");
			}
			double scale = Math.min(1.0,
					Math.min((double) iconSize / image.getWidth(), (double) iconSize / image.getHeight()));
			int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
			int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
			Image scaled = image.getScaledInstance(width, height, Image.SCALE_SMOOTH);
			return new ImageIcon(scaled);
		}
		return null;
	}
}
