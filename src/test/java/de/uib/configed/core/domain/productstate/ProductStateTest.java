/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.core.domain.productstate;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

class ProductStateTest {
	@Test
	void cacheStatusInfoCombinesStatusAndVersion() {
		Map<String, String> state = ProductState.createDefaultProductState();
		state.put(ProductState.KEY_CACHE_STATUS, "cached");
		state.put(ProductState.KEY_CACHE_VERSION, "26.06-1");
		state.put(ProductState.KEY_CACHE_INFO, "ready");

		ProductState.transform(state);

		assertEquals("cached (26.06-1): ready", state.get(ProductState.KEY_CACHE_STATUS_INFO));
	}

	@Test
	void cacheStatusInfoOmitsMissingVersion() {
		Map<String, String> state = ProductState.createDefaultProductState();
		state.put(ProductState.KEY_CACHE_STATUS, "failed");
		state.put(ProductState.KEY_CACHE_INFO, "download failed");

		ProductState.transform(state);

		assertEquals("failed: download failed", state.get(ProductState.KEY_CACHE_STATUS_INFO));
	}

	@Test
	void cacheStatusNoneIsNotDisplayed() {
		Map<String, String> state = ProductState.createDefaultProductState();
		state.put(ProductState.KEY_CACHE_VERSION, "26.06-1");
		state.put(ProductState.KEY_CACHE_INFO, "stale");

		ProductState.transform(state);

		assertEquals("", state.get(ProductState.KEY_CACHE_STATUS_INFO));
	}

	@Test
	void missingCacheRequestDefaultsToNone() {
		Map<String, String> state = ProductState.createDefaultProductState();
		state.put(ProductState.KEY_CACHE_REQUEST, "");

		ProductState.transform(state);

		assertEquals(ProductState.CACHE_REQUEST_NONE, state.get(ProductState.KEY_CACHE_REQUEST));
	}

	@Test
	void missingCacheAttributesDefaultToNoCacheData() {
		Map<String, String> state = ProductState.createDefaultProductState();
		state.remove(ProductState.KEY_CACHE_REQUEST);
		state.remove(ProductState.KEY_CACHE_STATUS);
		state.remove(ProductState.KEY_CACHE_VERSION);
		state.remove(ProductState.KEY_CACHE_INFO);

		ProductState.transform(state);

		assertEquals(ProductState.CACHE_REQUEST_NONE, state.get(ProductState.KEY_CACHE_REQUEST));
		assertEquals("", state.get(ProductState.KEY_CACHE_STATUS_INFO));
	}
}
