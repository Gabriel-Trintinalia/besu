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

import org.hyperledger.besu.consensus.common.bft.payload.Payload;
import org.hyperledger.besu.consensus.common.bft.payload.SignedData;
import org.hyperledger.besu.cryptoservices.NodeKey;

import org.apache.tuweni.bytes.Bytes32;

/**
 * Signs this validator's consensus messages: proposals, prepares, commits and round changes.
 *
 * <p>The default signs with the node key, so peers recover the author from the signature. A
 * validator with a key in another scheme returns {@link SignedData#createWithAuthor} instead, which
 * names the author; peers then check the signature with their {@link QbftMessageVerifier}.
 */
public interface QbftMessageSigner {

  /**
   * Signs a payload.
   *
   * @param <M> the payload type
   * @param payload the payload, whose round identifier gives the height
   * @return the signed payload
   * @throws org.hyperledger.besu.plugin.services.securitymodule.SecurityModuleException if the key
   *     cannot sign
   */
  <M extends Payload> SignedData<M> sign(M payload);

  /**
   * The default: an ECDSA signature by the node key.
   *
   * @param nodeKey the node key
   * @return the signer
   */
  static QbftMessageSigner nodeKey(final NodeKey nodeKey) {
    return new QbftMessageSigner() {
      @Override
      public <M extends Payload> SignedData<M> sign(final M payload) {
        return SignedData.create(
            payload, nodeKey.sign(Bytes32.wrap(payload.hashForSignature().getBytes())));
      }
    };
  }
}
