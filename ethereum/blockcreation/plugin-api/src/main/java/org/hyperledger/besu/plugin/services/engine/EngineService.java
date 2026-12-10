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
package org.hyperledger.besu.plugin.services.engine;

import org.hyperledger.besu.datatypes.Address;
import org.hyperledger.besu.datatypes.Hash;
import org.hyperledger.besu.plugin.data.BlockBody;
import org.hyperledger.besu.plugin.data.BlockHeader;
import org.hyperledger.besu.plugin.data.Withdrawal;
import org.hyperledger.besu.plugin.services.BesuService;

import java.util.List;
import java.util.Optional;

import org.apache.tuweni.bytes.Bytes32;

/**
 * In-process Engine API, for a consensus layer running inside the node as a plugin.
 *
 * <p>It has the semantics of {@code engine_newPayload}, {@code engine_forkchoiceUpdated} and {@code
 * engine_getPayload} on a post-merge chain, without JSON-RPC, JWT or payload (de)serialization.
 */
public interface EngineService extends BesuService {

  /** Status of a payload or forkchoice update, as defined by the Engine API. */
  enum Status {
    /** The payload, or the new head, is valid. */
    VALID,
    /** The payload, or the new head, is invalid. */
    INVALID,
    /** The node is missing data needed to validate. */
    SYNCING,
    /** The payload was accepted but not validated. */
    ACCEPTED
  }

  /**
   * Attributes to start building a payload on top of the forkchoice head.
   *
   * @param timestamp the payload timestamp, in seconds
   * @param prevRandao the prevRandao (mixHash) of the payload
   * @param feeRecipient the fee recipient (coinbase) of the payload
   * @param withdrawals the withdrawals to apply, required from Shanghai
   * @param parentBeaconBlockRoot the parent beacon block root, required from Cancun
   */
  record PayloadAttributes(
      long timestamp,
      Bytes32 prevRandao,
      Address feeRecipient,
      Optional<List<? extends Withdrawal>> withdrawals,
      Optional<Bytes32> parentBeaconBlockRoot) {}

  /**
   * Result of a {@link #newPayload} call.
   *
   * @param status the payload status
   * @param latestValidHash the latest valid ancestor, when known
   * @param validationError the reason the payload is invalid, when it is
   */
  record PayloadStatus(
      Status status, Optional<Hash> latestValidHash, Optional<String> validationError) {}

  /**
   * Result of a {@link #forkchoiceUpdated} call.
   *
   * @param payloadStatus the status of the new head
   * @param payloadId the identifier of the payload being built, when attributes were given
   */
  record ForkchoiceUpdatedResult(PayloadStatus payloadStatus, Optional<PayloadId> payloadId) {}

  /**
   * Identifier of a payload build process.
   *
   * @param value the 8-byte identifier
   */
  record PayloadId(long value) {}

  /**
   * A payload built by the node.
   *
   * @param header the block header
   * @param body the block body
   */
  record BuiltPayload(BlockHeader header, BlockBody body) {}

  /**
   * Validates a block and stores it, without changing the head.
   *
   * @param header the block header
   * @param body the block body
   * @return the payload status
   */
  PayloadStatus newPayload(BlockHeader header, BlockBody body);

  /**
   * Moves the head, safe and finalized blocks, and starts building a payload on the new head when
   * attributes are given.
   *
   * @param headBlockHash the new head
   * @param safeBlockHash the new safe block
   * @param finalizedBlockHash the new finalized block
   * @param payloadAttributes the attributes of the payload to build, if any
   * @return the status of the new head, and the payload identifier if a build started
   */
  ForkchoiceUpdatedResult forkchoiceUpdated(
      Hash headBlockHash,
      Hash safeBlockHash,
      Hash finalizedBlockHash,
      Optional<PayloadAttributes> payloadAttributes);

  /**
   * Returns the best payload built so far and stops its build process.
   *
   * @param payloadId the payload identifier returned by {@link #forkchoiceUpdated}
   * @return the payload, or empty if the identifier is unknown
   */
  Optional<BuiltPayload> getPayload(PayloadId payloadId);
}
