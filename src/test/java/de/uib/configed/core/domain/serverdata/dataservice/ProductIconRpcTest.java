/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.core.domain.serverdata.dataservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.uib.configed.core.domain.serverdata.RPCMethodName;
import de.uib.configed.core.infrastructure.OpsiServerVersionRetriever;
import de.uib.configed.core.infrastructure.ServerFacade;

class ProductIconRpcTest {
	@Test
	void requestsIconsWithEmptyAttributesAndProductFilter() {
		List<Map<String, Object>> icons = List.of(Map.of("productId", "product"));
		ServerFacade server = new ServerFacade(null, false) {
			@Override
			public Map<String, Object> retrieveResponse(RPCMethodName method, Object[] parameters) {
				assertEquals(RPCMethodName.PRODUCT_ICON_GET_OBJECTS, method);
				assertEquals(2, parameters.length);
				assertEquals(List.of(), parameters[0]);
				assertEquals(Map.of("productId", "product"), parameters[1]);
				return Map.of("result", icons);
			}
		};
		assertEquals(icons, ProductDataService.getProductIcons(server, version(true), "product"));
	}

	@Test
	void skipsRpcWhenServerDoesNotSupportProductIcons() {
		ServerFacade server = new ServerFacade(null, false) {
			@Override
			public Map<String, Object> retrieveResponse(RPCMethodName method, Object[] parameters) {
				throw new AssertionError("RPC must not be called");
			}
		};
		assertTrue(ProductDataService.getProductIcons(server, version(false), "product").isEmpty());
		assertTrue(ProductDataService.getProductIcons(server, null, "product").isEmpty());
	}

	private static OpsiServerVersionRetriever version(boolean supported) {
		return new OpsiServerVersionRetriever("https://server", "session") {
			@Override
			public boolean isServerVersionAtLeast(String compareVersion) {
				assertEquals("4.3.66.0", compareVersion);
				return supported;
			}
		};
	}
}
