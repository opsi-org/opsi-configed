/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.core.domain.productstate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.uib.configed.core.domain.serverdata.dataservice.ProductDataService;

public final class ProductState {
	private static Map<String, String> defaultProductState;

	// directly taken values
	public static final String KEY_LAST_STATE_CHANGE = "modificationTime";
	public static final String KEY_PRODUCT_VERSION = "productVersion";
	public static final String KEY_PACKAGE_VERSION = "packageVersion";
	public static final String KEY_LAST_ACTION = LastAction.KEY;
	public static final String KEY_INSTALLATION_STATUS = InstallationStatus.KEY;
	public static final String KEY_ACTION_REQUEST = ActionRequest.KEY;
	public static final String KEY_ACTION_PROGRESS = "actionProgress";
	public static final String KEY_ACTION_RESULT = ActionResult.KEY;
	public static final String KEY_PRODUCT_ID = "productId";
	public static final String KEY_CACHE_REQUEST = "cacheRequest";
	public static final String KEY_CACHE_STATUS = "cacheStatus";
	public static final String KEY_CACHE_VERSION = "cacheVersion";
	public static final String KEY_CACHE_INFO = "cacheInfo";
	public static final String CACHE_REQUEST_NONE = "none";
	public static final String CACHE_REQUEST_CACHE = "cache";

	public static final String KEY_PRODUCT_PRIORITY = "priority";
	public static final String KEY_ACTION_SEQUENCE = "actionSequence";

	// transformed values
	public static final String KEY_INSTALLATION_INFO = "installationInfo";
	public static final String KEY_VERSION_INFO = "versionInfo";
	public static final String KEY_CACHE_STATUS_INFO = "cacheStatusInfo";

	// additional values
	public static final String KEY_PRODUCT_NAME = "productName";

	public static final List<String> KEYS = List.of(KEY_PRODUCT_ID, KEY_PRODUCT_NAME, KEY_INSTALLATION_STATUS,
			KEY_INSTALLATION_INFO, KEY_ACTION_RESULT, KEY_ACTION_PROGRESS, KEY_LAST_ACTION, KEY_PRODUCT_PRIORITY,
			KEY_ACTION_SEQUENCE, KEY_ACTION_REQUEST, KEY_VERSION_INFO, KEY_PRODUCT_VERSION, KEY_PACKAGE_VERSION,
			KEY_CACHE_REQUEST, KEY_CACHE_STATUS, KEY_CACHE_VERSION, KEY_CACHE_INFO, KEY_CACHE_STATUS_INFO,
			KEY_LAST_STATE_CHANGE);

	// Empty constructor to prevent instantiation
	private ProductState() {
	}

	public static Map<String, String> createDefaultProductState() {
		Map<String, String> productState = new HashMap<>();
		productState.put(KEY_PRODUCT_ID, "");
		productState.put(KEY_PRODUCT_NAME, "");

		productState.put(KEY_INSTALLATION_STATUS, InstallationStatus.getLabel(InstallationStatus.NOT_INSTALLED));

		productState.put(KEY_ACTION_RESULT, LastAction.getLabel(ActionResult.NONE));
		productState.put(KEY_ACTION_PROGRESS, "");
		productState.put(KEY_LAST_ACTION, LastAction.getLabel(LastAction.NONE));

		productState.put(KEY_ACTION_REQUEST, ActionRequest.getLabel(ActionRequest.NONE));

		productState.put(KEY_PRODUCT_PRIORITY, "");
		productState.put(KEY_ACTION_SEQUENCE, "");

		productState.put(KEY_PRODUCT_VERSION, "");
		productState.put(KEY_PACKAGE_VERSION, "");
		productState.put(KEY_CACHE_REQUEST, CACHE_REQUEST_NONE);
		productState.put(KEY_CACHE_STATUS, CACHE_REQUEST_NONE);
		productState.put(KEY_CACHE_VERSION, "");
		productState.put(KEY_CACHE_INFO, "");

		productState.put(KEY_LAST_STATE_CHANGE, "");

		transform(productState);

		return productState;
	}

	public static Map<String, String> transform(Map<String, String> productState) {
		// transformed values
		StringBuilder installationInfo = new StringBuilder();
		// the reverse will be found in in setInstallationInfo in
		// InstallationStateTableModel

		LastAction lastAction = LastAction.produceFromLabel(productState.get(KEY_LAST_ACTION));

		if (!productState.get(KEY_ACTION_PROGRESS).isEmpty()) {
			ActionResult result = ActionResult.produceFromLabel(productState.get(KEY_ACTION_RESULT));
			if (result.getVal() == ActionResult.FAILED) {
				installationInfo.append(ActionResult.getDisplayLabel(result.getVal()));
				installationInfo.append(": ");
			}

			installationInfo.append(productState.get(KEY_ACTION_PROGRESS));
			installationInfo.append(" ( ");
			if (lastAction.getVal() > 0) {
				installationInfo.append(ActionRequest.getLabel(lastAction.getVal()));
			}

			installationInfo.append(" ) ");
		} else {
			ActionResult result = ActionResult.produceFromLabel(productState.get(KEY_ACTION_RESULT));
			if (result.getVal() == ActionResult.SUCCESSFUL || result.getVal() == ActionResult.FAILED) {
				installationInfo.append("");
				installationInfo.append(ActionResult.getDisplayLabel(result.getVal()));
			}
			// else

			if (lastAction.getVal() > 0) {
				installationInfo.append(" (");
				installationInfo.append(ActionRequest.getLabel(lastAction.getVal()));
				installationInfo.append(")");
			}
		}

		productState.put(KEY_INSTALLATION_INFO, installationInfo.toString());

		String versionInfo = "";

		if (!productState.get(KEY_PRODUCT_VERSION).isEmpty()) {
			versionInfo = productState.get(KEY_PRODUCT_VERSION) + ProductDataService.FOR_DISPLAY
					+ productState.get(KEY_PACKAGE_VERSION);
		}

		productState.put(KEY_VERSION_INFO, versionInfo);

		String cacheRequest = productState.get(KEY_CACHE_REQUEST);
		if (cacheRequest == null || cacheRequest.isEmpty()) {
			cacheRequest = CACHE_REQUEST_NONE;
		}
		productState.put(KEY_CACHE_REQUEST, cacheRequest);

		String cacheStatus = productState.get(KEY_CACHE_STATUS);
		if (cacheStatus == null || cacheStatus.isEmpty()) {
			cacheStatus = CACHE_REQUEST_NONE;
		}
		productState.put(KEY_CACHE_STATUS, cacheStatus);

		String cacheVersion = productState.get(KEY_CACHE_VERSION);
		if (cacheVersion == null) {
			cacheVersion = "";
		}
		productState.put(KEY_CACHE_VERSION, cacheVersion);

		String cacheInfo = productState.get(KEY_CACHE_INFO);
		if (cacheInfo == null) {
			cacheInfo = "";
		}
		productState.put(KEY_CACHE_INFO, cacheInfo);
		String cacheStatusInfo = "";
		if (!cacheStatus.isEmpty() && !CACHE_REQUEST_NONE.equals(cacheStatus)) {
			StringBuilder cacheInfoBuilder = new StringBuilder(cacheStatus);
			if (!cacheVersion.isEmpty()) {
				cacheInfoBuilder.append(" (").append(cacheVersion).append(")");
			}
			if (!cacheInfo.isEmpty()) {
				cacheInfoBuilder.append(": ").append(cacheInfo);
			}
			cacheStatusInfo = cacheInfoBuilder.toString();
		}

		productState.put(KEY_CACHE_STATUS_INFO, cacheStatusInfo);

		return productState;
	}

	public static Map<String, String> getDefaultProductState() {
		if (defaultProductState == null) {
			defaultProductState = createDefaultProductState();
		}

		return defaultProductState;
	}
}
