/*
 * Copyright contributors to Besu.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
 * an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations under the License.
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.hyperledger.besu.consensus.qbft.core.types;

import org.hyperledger.besu.consensus.common.bft.payload.SignedData;

/**
 * Checks the signatures of received consensus messages, including those embedded in proposals and
 * round changes, before they are handled or gossiped.
 *
 * <p>The default accepts ECDSA signatures, whose author is recovered from the signature, and
 * rejects signatures that only name their author. A chain whose validators sign in other schemes
 * checks each signature against the key its author has at the message's height, and must also
 * reject ECDSA signatures from validators that sign in another scheme.
 */
@FunctionalInterface
public interface QbftMessageVerifier {

  /**
   * Checks a signed payload.
   *
   * @param message the signed payload, whose round identifier gives the height
   * @return true if the author signed it
   */
  boolean verify(SignedData<?> message);

  /**
   * The default: the author must be recovered from an ECDSA signature.
   *
   * @return the verifier
   */
  static QbftMessageVerifier ecRecover() {
    return SignedData::isAuthorRecovered;
  }
}
