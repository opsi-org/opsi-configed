/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.gui.features.productpage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

class ProductIconLoaderTest {
	private static byte[] png(int width, int height) throws IOException {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	private static Map<String, Object> icon(String id, String version, String packageVersion, String variant,
			String mediaType, Object data) {
		return Map.of("productId", id, "productVersion", version, "packageVersion", packageVersion, "variant",
				variant, "mediaType", mediaType, "data", data);
	}

	@Test
	void choosesMatchingDefaultPngAndScalesProportionally() throws IOException {
		String data = Base64.getEncoder().encodeToString(png(512, 256));
		List<Map<String, Object>> icons = List.of(icon("product", "old", "1", "default", "image/png", data),
				icon("product", "1", "2", "other", "image/png", data),
				icon("product", "1", "2", "default", "image/svg+xml", data),
				icon("product", "1", "2", "default", "image/png", data));

		ImageIcon result = ProductIconLoader.decodeIcon(icons, "product", "1", "2");
		assertNotNull(result);
		assertEquals(64, result.getIconWidth());
		assertEquals(32, result.getIconHeight());
		assertNull(ProductIconLoader.decodeIcon(icons, "product", "1", "3"));
	}

	@Test
	void supportsBinaryDataAndRejectsInvalidImages() throws IOException {
		ImageIcon result = ProductIconLoader.decodeIcon(
				List.of(icon("product", "1", "1", "default", "image/png", png(20, 10))), "product", "1", "1");
		assertEquals(20, result.getIconWidth());
		assertEquals(10, result.getIconHeight());
		assertThrows(IllegalArgumentException.class, () -> ProductIconLoader.decodeIcon(
				List.of(icon("product", "1", "1", "default", "image/png", "not-base64!")), "product", "1", "1"));
		assertThrows(IllegalArgumentException.class, () -> ProductIconLoader.decodeIcon(
				List.of(icon("product", "1", "1", "default", "image/png", new byte[] { 1, 2 })), "product", "1",
				"1"));
	}

	@Test
	void ignoresEarlierResponseAfterSelectionChanges() throws Exception {
		CountDownLatch oldRequestStarted = new CountDownLatch(1);
		CountDownLatch releaseOldRequest = new CountDownLatch(1);
		CountDownLatch oldRequestReturned = new CountDownLatch(1);
		CountDownLatch newIconShown = new CountDownLatch(1);
		CountDownLatch oldIconShown = new CountDownLatch(1);
		byte[] oldPng = png(12, 12);
		byte[] newPng = png(24, 24);
		JLabel label = new JLabel();
		label.addPropertyChangeListener("icon", event -> {
			if (event.getNewValue() instanceof ImageIcon image) {
				if (image.getIconWidth() == 24) {
					newIconShown.countDown();
				} else if (image.getIconWidth() == 12) {
					oldIconShown.countDown();
				}
			}
		});
		ProductIconLoader loader = new ProductIconLoader(label, id -> {
			if ("old".equals(id)) {
				oldRequestStarted.countDown();
				try {
					if (!releaseOldRequest.await(5, TimeUnit.SECONDS)) {
						throw new IllegalStateException("Timed out waiting to release old request");
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new IllegalStateException(e);
				} finally {
					oldRequestReturned.countDown();
				}
				return List.of(icon(id, "1", "1", "default", "image/png", oldPng));
			}
			return List.of(icon(id, "1", "1", "default", "image/png", newPng));
		});

		try {
			SwingUtilities.invokeAndWait(() -> loader.load("old", "1", "1"));
			assertTrue(oldRequestStarted.await(5, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(() -> loader.load("new", "1", "1"));
			assertTrue(newIconShown.await(5, TimeUnit.SECONDS));
			releaseOldRequest.countDown();
			assertTrue(oldRequestReturned.await(5, TimeUnit.SECONDS));
			assertFalse(oldIconShown.await(500, TimeUnit.MILLISECONDS));
			SwingUtilities.invokeAndWait(() -> {
				assertEquals(24, label.getIcon().getIconWidth());
				loader.clear();
				assertNull(label.getIcon());
				assertTrue(label.isVisible());
			});
		} finally {
			releaseOldRequest.countDown();
		}
	}

	@Test
	void clearingSelectionDiscardsPendingResponse() throws Exception {
		CountDownLatch requestStarted = new CountDownLatch(1);
		CountDownLatch releaseRequest = new CountDownLatch(1);
		CountDownLatch requestReturned = new CountDownLatch(1);
		CountDownLatch iconShown = new CountDownLatch(1);
		byte[] data = png(16, 16);
		JLabel label = new JLabel();
		label.addPropertyChangeListener("icon", event -> {
			if (event.getNewValue() != null) {
				iconShown.countDown();
			}
		});
		ProductIconLoader loader = new ProductIconLoader(label, id -> {
			requestStarted.countDown();
			try {
				if (!releaseRequest.await(5, TimeUnit.SECONDS)) {
					throw new IllegalStateException("Timed out waiting to release request");
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(e);
			} finally {
				requestReturned.countDown();
			}
			return List.of(icon(id, "1", "1", "default", "image/png", data));
		});

		try {
			SwingUtilities.invokeAndWait(() -> loader.load("product", "1", "1"));
			assertTrue(requestStarted.await(5, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(loader::clear);
			releaseRequest.countDown();
			assertTrue(requestReturned.await(5, TimeUnit.SECONDS));
			assertFalse(iconShown.await(500, TimeUnit.MILLISECONDS));
			SwingUtilities.invokeAndWait(() -> assertNull(label.getIcon()));
		} finally {
			releaseRequest.countDown();
		}
	}
}
