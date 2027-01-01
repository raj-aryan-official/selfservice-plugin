/**
 * Copyright since 2027 Mifos Initiative
 *
 * <p>This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy
 * of the MPL was not distributed with this file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.apache.fineract.selfservice.shareholder.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ShareholderSubmissionTimeTest {

  private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 1, 10, 0);

  @Test
  void firstSubmissionUsesTheCurrentSecond() {
    assertThat(ShareholderVerificationService.nextSubmissionTime(NOW.plusNanos(123), null))
        .isEqualTo(NOW);
  }

  @Test
  void rapidResubmissionHasADifferentReviewTimestamp() {
    assertThat(ShareholderVerificationService.nextSubmissionTime(NOW, NOW))
        .isEqualTo(NOW.plusSeconds(1));
    assertThat(ShareholderVerificationService.nextSubmissionTime(NOW, NOW.plusSeconds(1)))
        .isEqualTo(NOW.plusSeconds(2));
  }

  @Test
  void clockMovingBackwardsDoesNotReuseAnEarlierReviewTimestamp() {
    assertThat(ShareholderVerificationService.nextSubmissionTime(NOW.minusSeconds(1), NOW))
        .isEqualTo(NOW.plusSeconds(1));
    assertThat(ShareholderVerificationService.nextSubmissionTime(NOW.plusSeconds(5), NOW))
        .isEqualTo(NOW.plusSeconds(5));
  }
}
