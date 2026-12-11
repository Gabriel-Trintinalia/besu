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

import org.hyperledger.besu.crypto.SECPSignature;
import org.hyperledger.besu.crypto.SignatureAlgorithmFactory;
import org.hyperledger.besu.datatypes.Address;
import org.hyperledger.besu.datatypes.Hash;
import org.hyperledger.besu.ethereum.core.Util;

import org.apache.tuweni.bytes.Bytes;

/**
 * Checks that a commit seal was made by a given validator, the pair of {@link
 * QbftCommitSealSigner}.
 */
@FunctionalInterface
public interface QbftCommitSealVerifier {

  /**
   * Checks a commit seal.
   *
   * @param height the height of the block, whose validator set the validator belongs to
   * @param validator the validator that sent the seal
   * @param commitHash the hash of the block with the commit round in place
   * @param seal the seal, as received; it may be malformed
   * @return whether the seal is the validator's signature over the commit hash
   */
  boolean verify(long height, Address validator, Hash commitHash, Bytes seal);

  /**
   * The default check: the seal is an ECDSA signature that recovers to the validator's address.
   *
   * @return the verifier
   */
  static QbftCommitSealVerifier ecRecover() {
    return (height, validator, commitHash, seal) -> {
      final SECPSignature signature;
      try {
        signature = SignatureAlgorithmFactory.getInstance().decodeSignature(seal);
      } catch (final RuntimeException e) {
        return false;
      }
      // signatureToAddress returns null when the signature does not recover
      return validator.equals(Util.signatureToAddress(signature, commitHash));
    };
  }
}
