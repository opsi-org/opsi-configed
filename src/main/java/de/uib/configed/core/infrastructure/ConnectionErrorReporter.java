/**
 * Copyright (c) UIB GmbH <info@uib.de>
 * License: AGPL-3.0
 * This file is part of OPSI - https://www.opsi.org
 */

package de.uib.configed.core.infrastructure;

import java.awt.event.ActionEvent;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import de.uib.configed.app.Main;
import de.uib.configed.core.domain.serverdata.PersistenceControllerFactory;
import de.uib.configed.core.infrastructure.certificate.CertificateManager;
import de.uib.configed.core.infrastructure.messagebus.Messagebus;
import de.uib.configed.gui.Configed;
import de.uib.configed.gui.ConfigedMain;
import de.uib.configed.gui.MainFrame;
import de.uib.configed.gui.share.swing.SeparatedDocument;
import de.uib.configed.share.logging.Logging;

/**
 * {@code ConnectionErrorReporter} reports connection errors, that occur during
 * the connection, to the users graphically. Different connection errors are
 * handled differently (i.e. different dialogs are displayed to the user).
 * <p>
 * {@code ConnectionErrorReporter} is built using the Singleton design pattern.
 */
public final class ConnectionErrorReporter {
	private static ConnectionErrorReporter instance;
	private static final AtomicBoolean dialogOpened = new AtomicBoolean(false);
	private ConnectionState conStat;
	private final BooleanSupplier generalErrorsAllowed;

	private ConnectionErrorReporter(ConnectionState conStat, BooleanSupplier generalErrorsAllowed) {
		this.conStat = conStat;
		this.generalErrorsAllowed = generalErrorsAllowed;
	}

	/**
	 * Constructs new instance of {@link ConnectionErrorReporter} with provided
	 * information.
	 * <p>
	 * {@link ConnectionState} is used to indicate the connection state. The
	 * connection state changes based on the user's choice.
	 * 
	 * @param conState current connection state.
	 * @return new instance of {@link ConnectionErrorReporter}.
	 */
	public static synchronized ConnectionErrorReporter getNewInstance(ConnectionState conStat) {
		return getNewInstance(conStat, () -> true);
	}

	static synchronized ConnectionErrorReporter getNewInstance(ConnectionState conStat,
			BooleanSupplier generalErrorsAllowed) {
		instance = new ConnectionErrorReporter(conStat, generalErrorsAllowed);
		return instance;
	}

	/**
	 * Retrievies current instance of {@link ConnectionErrorReporter}.
	 * 
	 * @return current instance of {@link ConnectionErrorReporter}.
	 */
	public static synchronized ConnectionErrorReporter getInstance() {
		return instance;
	}

	public static synchronized void destroyInstance() {
		instance = null;
	}

	public void notify(String message, ConnectionErrorType errorType) {
		switch (errorType) {
		case FAILED_CERTIFICATE_VALIDATION_ERROR -> displayFailedCertificateValidationDialog(message);
		case FAILED_CERTIFICATE_DOWNLOAD_ERROR, INVALID_HOSTNAME_ERROR, TIMEOUT_ERROR, GENERAL_ERROR -> displayGeneralDialog(
				message);
		case MFA_ERROR -> displayMFADialog();
		default -> Logging.notice(this, "unhandeld error type: ", errorType);
		}
	}

	private void displayFailedCertificateValidationDialog(String message) {
		JButton alwaysTrust = new JButton(Configed.getResourceValue("ConnectionErrorReporter.alwaysTrust"));
		alwaysTrust.setToolTipText(Configed.getResourceValue("ConnectionErrorReporter.alwaysTrustTooltip"));

		JButton trustOnce = new JButton(Configed.getResourceValue("ConnectionErrorReporter.trustOnlyOnce"));
		trustOnce.setToolTipText(Configed.getResourceValue("ConnectionErrorReporter.trustOnlyOnceTooltip"));

		JOptionPane pane = new JOptionPane();
		pane.setMessageType(JOptionPane.WARNING_MESSAGE);
		pane.setMessage(message);
		pane.setOptions(new Object[] { alwaysTrust, trustOnce, Configed.getResourceValue("buttonCancel") });

		JDialog dialog = pane.createDialog(ConfigedMain.getVisibleFrame(),
				Configed.getResourceValue("ConnectionErrorReporter.failedServerVerification"));

		// We need to add action listeners to the buttons, because otherwise 
		// the dialog will not close and nothing would happen
		alwaysTrust.addActionListener((ActionEvent event) -> {
			dialog.setVisible(false);

			CertificateManager.downloadCertificateFile();
			CertificateManager.saveCertificate();
			if (conStat.getState() != ConnectionState.INTERRUPTED) {
				conStat = new ConnectionState(ConnectionState.RETRY_CONNECTION);
			}
		});

		trustOnce.addActionListener((ActionEvent event) -> {
			dialog.setVisible(false);

			CertificateManager.downloadCertificateFile();
			if (conStat.getState() != ConnectionState.INTERRUPTED) {
				conStat = new ConnectionState(ConnectionState.RETRY_CONNECTION);
			}
		});

		dialog.setVisible(true);

		// This means, we canceled/closed the dialog or we clicked on the cancel button
		if (pane.getValue() == null || pane.getValue().equals(Configed.getResourceValue("buttonCancel"))) {
			conStat = new ConnectionState(ConnectionState.INTERRUPTED);
		}
	}

	private void displayGeneralDialog(String message) {
		runOnEventDispatchThread(() -> {
			if (!generalErrorsAllowed.getAsBoolean()) {
				Logging.debug(this, "Connection error dialog suppressed while MFA recovery is pending");
				return;
			}
			if (!dialogOpened.compareAndSet(false, true)) {
				return;
			}
			JOptionPane.showMessageDialog(ConfigedMain.getVisibleFrame(), message,
					Configed.getResourceValue("LoginDialog.noConnectionMessageDialog.title"),
					JOptionPane.OK_CANCEL_OPTION);
			conStat = new ConnectionState(ConnectionState.INTERRUPTED);
			dialogOpened.set(false);
		});
	}

	private void displayMFADialog() {
		Logging.info("Unauthorized, show password dialog");
		Logging.clearErrorListAndHide();
		JPasswordField otpField = new JPasswordField();

		otpField.setDocument(new SeparatedDocument(new char[] { '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' }, 6,
				Character.MIN_VALUE, 6, true));

		displayConfirmDialogInEventDispatchThread(
				new Object[] { Configed.getResourceValue("ConnectionErrorReporter.provideNewTOTP"), otpField },
				Configed.getResourceValue("ConnectionErrorReporter.enterNewPassword"),
				() -> reconnectOTP(new String(otpField.getPassword())),
				() -> SwingUtilities.invokeLater(this::displayCancelConfigedDialog));
	}

	private static void reconnectOTP(String otp) {
		if (Messagebus.getInstance() != null) {
			Messagebus.getInstance().disconnect();
		}
		PersistenceControllerFactory.getPersistenceController().getExecutioner().setOTP(otp);

		MainFrame.resetInstanceData();
		MainFrame.restartConfiged();
	}

	private void displayCancelConfigedDialog() {
		displayConfirmDialogInEventDispatchThread(
				Configed.getResourceValue("ConnectionErrorReporter.closeConfigedInfo"),
				Configed.getResourceValue("ConnectionErrorReporter.closeConfigedTitle"),
				() -> Main.endApp(Main.NO_ERROR), () -> SwingUtilities.invokeLater(this::displayMFADialog));
	}

	private static void displayConfirmDialogInEventDispatchThread(Object message, String title, Runnable onOK,
			Runnable onCancel) {
		if (!dialogOpened.compareAndSet(false, true)) {
			return;
		}

		runOnEventDispatchThread(() -> showConfirmDialog(message, title, onOK, onCancel));
	}

	private static void showConfirmDialog(Object message, String title, Runnable onOK, Runnable onCancel) {
		try {
			int answer = JOptionPane.showConfirmDialog(ConfigedMain.getVisibleFrame(), message, title,
					JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
			if (answer == JOptionPane.OK_OPTION) {
				onOK.run();
			} else {
				onCancel.run();
			}
		} finally {
			dialogOpened.set(false);
		}
	}

	/**
	 * Ensures that the provided Runnable executes on the Swing Event Dispatch
	 * Thread (EDT). If the current thread is the EDT, the task runs
	 * immediately; otherwise, it is executed synchronously on the EDT using
	 * invokeLater.
	 *
	 * @param runnable the task to be executed on the EDT
	 */
	private static void runOnEventDispatchThread(Runnable runnable) {
		if (SwingUtilities.isEventDispatchThread()) {
			runnable.run();
		} else {
			SwingUtilities.invokeLater(runnable);
		}
	}

	/**
	 * Retrieves connection state after user's choice.
	 * <p>
	 * Depending on the user's choice, a connection can be in the following
	 * states:
	 * <p>
	 * <ul>
	 * <li>{@code INTERRUPTED} indicates that the user was informed about the
	 * error, and that nothing could be done to resolve the error or user has
	 * ignored the error.</li>
	 * <li>{@code RETRY_CONNECTION} indicates that the user was informed about
	 * the error, and that the error was resolved.</li>
	 * </ul>
	 * 
	 * @return connection state.
	 */
	public ConnectionState getConnectionState() {
		return conStat;
	}
}
