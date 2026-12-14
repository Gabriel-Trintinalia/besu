/*
 * Copyright ConsenSys AG.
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
package org.hyperledger.besu.consensus.common.bft.payload;

import org.hyperledger.besu.crypto.SECPSignature;
import org.hyperledger.besu.crypto.SignatureAlgorithmFactory;
import org.hyperledger.besu.datatypes.Address;
import org.hyperledger.besu.datatypes.Hash;
import org.hyperledger.besu.ethereum.core.Util;
import org.hyperledger.besu.ethereum.rlp.BytesValueRLPOutput;
import org.hyperledger.besu.ethereum.rlp.RLPOutput;

import java.math.BigInteger;
import java.util.Objects;
import java.util.StringJoiner;

import org.apache.tuweni.bytes.Bytes;
import org.jspecify.annotations.Nullable;

/**
 * A payload and its author's signature.
 *
 * <p>Usually an ECDSA signature, from which the author is recovered, written as {@code [payload,
 * signature]}. A scheme that cannot recover its signer, such as a hash-based one, names the author
 * instead, written as {@code [payload, signature, author]}: until a consensus protocol has checked
 * such a signature against the author's key, it proves nothing.
 *
 * @param <M> the type parameter of Payload
 */
public class SignedData<M extends Payload> implements Authored {

  private static final BigInteger HALF_CURVE_ORDER =
      SignatureAlgorithmFactory.getInstance().getHalfCurveOrder();

  private final Address sender;
  private final Bytes signature;
  private final boolean authorRecovered;
  private final M unsignedPayload;

  /**
   * Create signed data.
   *
   * @param <T> the type parameter
   * @param payload the payload
   * @param signature the signature
   * @return the signed data
   * @throws IllegalArgumentException if the signature is invalid or does not recover to an address
   */
  public static <T extends Payload> SignedData<T> create(
      final T payload, final SECPSignature signature) {
    final Hash msgHash = payload.hashForSignature();
    if (!(signature.getS().compareTo(HALF_CURVE_ORDER) <= 0)) {
      throw new IllegalArgumentException("Signature is invalid");
    }
    return new SignedData<>(
        payload, Util.signatureToAddress(signature, msgHash), signature.encodedBytes(), true);
  }

  /**
   * Create signed data that names its author, for a signature the author cannot be recovered from.
   * The signature is not checked here.
   *
   * @param <T> the type parameter
   * @param payload the payload
   * @param author the author
   * @param signature the signature, in the author's scheme
   * @return the signed data
   */
  public static <T extends Payload> SignedData<T> createWithAuthor(
      final T payload, final Address author, final Bytes signature) {
    return new SignedData<>(payload, author, signature, false);
  }

  private SignedData(
      final M unsignedPayload,
      final @Nullable Address sender,
      final Bytes signature,
      final boolean authorRecovered) {
    // Util.signatureToAddress returns null when the signature does not recover. Signed entries
    // embedded in other messages (prepares, round changes) are not covered by the outer signature,
    // and the author is later looked up in natural-ordering sets that throw on null, so reject it
    // here, while the message is decoded and before it is validated or gossiped.
    if (sender == null) {
      throw new IllegalArgumentException("Signature does not recover to an address");
    }
    this.unsignedPayload = unsignedPayload;
    this.sender = sender;
    this.signature = signature;
    this.authorRecovered = authorRecovered;
  }

  /**
   * The signature, encoded.
   *
   * @return the signature
   */
  public Bytes getSignature() {
    return signature;
  }

  /**
   * Whether the author was recovered from an ECDSA signature, which proves it, rather than named.
   *
   * @return true if recovered
   */
  public boolean isAuthorRecovered() {
    return authorRecovered;
  }

  @Override
  public Address getAuthor() {
    return sender;
  }

  /**
   * Gets payload.
   *
   * @return the payload
   */
  public M getPayload() {
    return unsignedPayload;
  }

  /**
   * Write to.
   *
   * @param output the output
   */
  public void writeTo(final RLPOutput output) {
    output.startList();
    unsignedPayload.writeTo(output);
    output.writeBytes(signature);
    if (!authorRecovered) {
      output.writeBytes(sender.getBytes());
    }
    output.endList();
  }

  /**
   * Encode.
   *
   * @return the bytes
   */
  public Bytes encode() {
    final BytesValueRLPOutput rlpEncode = new BytesValueRLPOutput();
    writeTo(rlpEncode);
    return rlpEncode.encoded();
  }

  @Override
  public boolean equals(final Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    final SignedData<?> that = (SignedData<?>) o;
    return Objects.equals(sender, that.sender)
        && Objects.equals(signature, that.signature)
        && Objects.equals(unsignedPayload, that.unsignedPayload);
  }

  @Override
  public int hashCode() {
    return Objects.hash(sender, signature, unsignedPayload);
  }

  @Override
  public String toString() {
    return new StringJoiner(", ", SignedData.class.getSimpleName() + "[", "]")
        .add("sender=" + sender)
        .add(
            "signature="
                + (authorRecovered ? signature : signature.size() + " bytes, author named"))
        .add("unsignedPayload=" + unsignedPayload)
        .toString();
  }
}
