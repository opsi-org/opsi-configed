/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.core.domain.serverdata.dataservice;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Function;

import javax.imageio.ImageIO;

public class ProductIconCache {
	private record Key(String id, String productVersion, String packageVersion) {
	}

	private final Function<String, List<Map<String, Object>>> fetchIcons;
	private final Map<Key, FutureTask<BufferedImage>> icons = new HashMap<>();
	private volatile long generation;

	public ProductIconCache(Function<String, List<Map<String, Object>>> fetchIcons) {
		this.fetchIcons = fetchIcons;
	}

	public BufferedImage get(String productId, String productVersion, String packageVersion) {
		Key key = new Key(productId, productVersion, packageVersion);
		FutureTask<BufferedImage> task;
		synchronized (icons) {
			task = icons.computeIfAbsent(key, k -> new FutureTask<>(
					() -> decodeIcon(fetchIcons.apply(k.id()), k.id(), k.productVersion(), k.packageVersion())));
		}
		task.run();
		try {
			return task.get();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while loading product icon", e);
		} catch (ExecutionException e) {
			synchronized (icons) {
				icons.remove(key, task);
			}
			if (e.getCause() instanceof RuntimeException runtimeException) {
				throw runtimeException;
			}
			if (e.getCause() instanceof Error error) {
				throw error;
			}
			throw new IllegalStateException("Could not load product icon", e.getCause());
		}
	}

	public long generation() {
		return generation;
	}

	public void clear() {
		synchronized (icons) {
			icons.clear();
			generation++;
		}
	}

	public static BufferedImage decodeIcon(List<Map<String, Object>> icons, String productId, String productVersion,
			String packageVersion) {
		for (Map<String, Object> icon : icons) {
			if (!(icon.get("productId") instanceof String) || !(icon.get("productVersion") instanceof String)
					|| !(icon.get("packageVersion") instanceof String) || !(icon.get("variant") instanceof String)
					|| !(icon.get("mediaType") instanceof String)) {
				throw new IllegalArgumentException("Invalid product icon metadata");
			}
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
					throw new IllegalArgumentException("Invalid Base64 product icon data", e);
				}
			} else if (data instanceof byte[] binary) {
				bytes = binary;
			} else {
				throw new IllegalArgumentException("Missing or invalid product icon data");
			}
			BufferedImage image;
			try {
				image = ImageIO.read(new ByteArrayInputStream(bytes));
			} catch (IOException e) {
				throw new UncheckedIOException("Could not decode product icon image", e);
			}
			if (image == null) {
				throw new IllegalArgumentException("Invalid product icon image");
			}
			return image;
		}
		return null;
	}
}
