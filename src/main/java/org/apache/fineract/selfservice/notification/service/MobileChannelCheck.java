/**
 * Copyright since 2026 Mifos Initiative
 *
 * <p>This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy
 * of the MPL was not distributed with this file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.apache.fineract.selfservice.notification.service;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.extern.slf4j.Slf4j;

/** Waits a short time to know whether a mobile number can be reached. */
@Slf4j
public final class MobileChannelCheck {

  /** How long a request waits for the answer. */
  static final int WAIT_SECONDS = 5;

  private MobileChannelCheck() {}

  /**
   * Without an answer in time the message would not go out either, so it counts as unavailable.
   * Call it with no transaction open: the wait would hold a database connection.
   *
   * @see SelfServiceNotificationService#canReachMobile(boolean, String)
   */
  public static boolean canReachMobile(
      SelfServiceNotificationService notificationService, boolean smsOrWhatsappOnly, String email) {
    try {
      return notificationService
          .canReachMobile(smsOrWhatsappOnly, email)
          .get(WAIT_SECONDS, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    } catch (ExecutionException | TimeoutException e) {
      log.warn("The mobile channel could not be checked: {}", e.toString());
      return false;
    }
  }
}
