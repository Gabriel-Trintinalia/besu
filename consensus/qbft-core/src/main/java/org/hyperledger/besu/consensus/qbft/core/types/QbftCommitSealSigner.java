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

import org.hyperledger.besu.cryptoservices.NodeKey;
import org.hyperledger.besu.datatypes.Hash;

import org.apache.tuweni.bytes.Bytes;
import org.apache.tuweni.bytes.Bytes32;

/**
 * Creates this validator's commit seal: its signature over the commit hash of a proposed block.
 *
 * <p>The seal travels in Commit messages and ends up in the sealed block as opaque bytes, so a
 * chain can use any signature scheme its {@link QbftCommitSealVerifier} accepts.
 */
@FunctionalInterface
public interface QbftCommitSealSigner {

  /**
   * Signs a commit hash.
   *
   * @param height the height of the block
   * @param commitHash the hash of the block with the commit round in place
   * @return the commit seal
   * @throws org.hyperledger.besu.plugin.services.securitymodule.SecurityModuleException if the key
   *     cannot sign
   */
  Bytes sign(long height, Hash commitHash);

  /**
   * The default seal: an ECDSA signature by the node key, which peers check with {@link
   * QbftCommitSealVerifier#ecRecover()}.
   *
   * @param nodeKey the node key
   * @return the signer
   */
  static QbftCommitSealSigner nodeKey(final NodeKey nodeKey) {
    return (height, commitHash) -> nodeKey.sign(Bytes32.wrap(commitHash.getBytes())).encodedBytes();
  }
}
