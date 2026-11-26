/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.core.domain.serverdata;

import java.util.regex.Pattern;

import de.uib.configed.core.domain.serverdata.dataservice.UserDataService;
import de.uib.configed.core.infrastructure.ConnectionState;
import de.uib.configed.core.infrastructure.HostData;
import de.uib.configed.core.infrastructure.certificate.CertificateManager;
import de.uib.configed.core.infrastructure.certificate.CertificateValidatorFactory;
import de.uib.configed.share.logging.Logging;

public final class PersistenceControllerFactory {
	private static final Pattern OTP_PATTERN = Pattern.compile("^[\\d]{6}$");
	private static OpsiServiceNOMPersistenceController staticPersistControl;

	private static boolean isMFAEnabled;

	// private constructor to hide the implicit public one
	private PersistenceControllerFactory() {
	}

	/**
	 * This creation method constructs a new Controller instance and lets a
	 * static variable point to it When next time we need a Controller we can
	 * choose if we take the already constructed one - returned from the static
	 * method getPersistenceController - or construct a new one. If user, server
	 * and otp is empty we try to use sso.
	 */
	public static OpsiServiceNOMPersistenceController getNewPersistenceController(HostData hostData) {
		Logging.info("getNewPersistenceController");

		if (!hostData.getOtp().isEmpty() && !OTP_PATTERN.matcher(hostData.getOtp()).matches()) {
			Logging.error("One Time Password (OTP) should only contain digits and be 6 characters long.");
			return null;
		}

		OpsiServiceNOMPersistenceController persistenceController = new OpsiServiceNOMPersistenceController(hostData);
		if (hostData.useSSO() && persistenceController.getExecutioner() == null) {
			Logging.error("Failed to create a PersistenceController instance using sso.");
			return null;
		}
		Logging.info("a PersistenceController initiated by option sqlAndGetRows got ", persistenceController == null);

		Logging.info("a PersistenceController initiated, got null? ", persistenceController == null);

		CacheManager.getInstance().clearAllCachedData();

		while (persistenceController.getConnectionState().getState() == ConnectionState.UNDEFINED
				|| persistenceController.getConnectionState().getState() == ConnectionState.RETRY_CONNECTION) {
			persistenceController.getDataServices().user.checkMultiFactorAuthenticationPD(hostData.getUser());
		}

		staticPersistControl = persistenceController;

		if (persistenceController.getConnectionState().getState() == ConnectionState.CONNECTED) {
			Logging.debug("PersistenceControllerFactory.getNewPersistenceController() - connected");
			UserDataService userDataService = persistenceController.getDataServices().user;
			Logging.debug("PersistenceControllerFactory.getNewPersistenceController() - userDataService:",
					userDataService);

			if (!hostData.useSSO()) {
				HostData connectionHostData = persistenceController.getExecutioner().getHostData();
				connectionHostData.useMFA(userDataService.usesMFA());
				normalizeCombinedMFACredentials(connectionHostData);
				Logging.debug(
						"PersistenceControllerFactory.getNewPersistenceController() - isMultiFactorAuthenticationEnabled:",
						connectionHostData.useMFA());
			}

			ParallelTaskExecutor executor = new ParallelTaskExecutor();
			executor.runInParallel(() -> persistenceController.getDataServices().userRoles.checkConfigurationPD());
			if (!CertificateValidatorFactory.isCertificateVerificationDisabled()) {
				executor.runInParallel(CertificateManager::updateCertificate);
			}
			executor.waitForCompletion();
		}

		return staticPersistControl;
	}

	static void normalizeCombinedMFACredentials(HostData hostData) {
		if (!hostData.useMFA() || hostData.useSSO() || (hostData.getOtp() != null && !hostData.getOtp().isEmpty())) {
			return;
		}
		String password = hostData.getPassword();
		if (password == null || password.length() <= 6) {
			return;
		}
		int otpOffset = password.length() - 6;
		String otp = password.substring(otpOffset);
		if (OTP_PATTERN.matcher(otp).matches()) {
			hostData.setPassword(password.substring(0, otpOffset));
			hostData.setOtp(otp);
		}
	}

	public static OpsiServiceNOMPersistenceController getPersistenceController() {
		return staticPersistControl;
	}

	public static ConnectionState getConnectionState() {
		if (staticPersistControl == null) {
			Logging.info("PersistenceControllerFactory getConnectionState,  staticPersistControl null");

			return ConnectionState.ConnectionUndefined;
		}

		ConnectionState result = staticPersistControl.getConnectionState();
		Logging.info("PersistenceControllerFactory getConnectionState ", result);
		return result;
	}

	public static boolean isMFAEnabled() {
		return isMFAEnabled;
	}
}
