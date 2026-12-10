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
package org.hyperledger.besu.services;

import org.hyperledger.besu.consensus.merge.MergeContext;
import org.hyperledger.besu.consensus.merge.PayloadWrapper;
import org.hyperledger.besu.consensus.merge.blockcreation.MergeMiningCoordinator;
import org.hyperledger.besu.consensus.merge.blockcreation.MergeMiningCoordinator.ForkchoiceResult;
import org.hyperledger.besu.consensus.merge.blockcreation.PayloadIdentifier;
import org.hyperledger.besu.consensus.merge.blockcreation.PreparePayloadArgsBuilder;
import org.hyperledger.besu.datatypes.GWei;
import org.hyperledger.besu.datatypes.Hash;
import org.hyperledger.besu.ethereum.BlockProcessingResult;
import org.hyperledger.besu.ethereum.ProtocolContext;
import org.hyperledger.besu.ethereum.core.Block;
import org.hyperledger.besu.ethereum.core.BlockBody;
import org.hyperledger.besu.ethereum.core.BlockHeader;
import org.hyperledger.besu.ethereum.core.Withdrawal;
import org.hyperledger.besu.plugin.services.engine.EngineService;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@link EngineService} backed by the node's {@link MergeMiningCoordinator}.
 *
 * <p>Follows the same steps as the {@code engine_*} JSON-RPC methods, minus parameter parsing and
 * fork-window checks, which belong to the RPC layer. Like the RPC methods, {@code newPayload} and
 * {@code forkchoiceUpdated} are applied one at a time, in call order, whichever threads call them.
 */
public class EngineServiceImpl implements EngineService {
  private static final Logger LOG = LoggerFactory.getLogger(EngineServiceImpl.class);

  private final MergeMiningCoordinator mergeCoordinator;
  private final MergeContext mergeContext;
  private final ProtocolContext protocolContext;
  private final ReentrantLock chainUpdateLock = new ReentrantLock(true);

  /**
   * Creates the service.
   *
   * @param mergeCoordinator the merge mining coordinator
   * @param protocolContext the protocol context, holding a {@link MergeContext}
   */
  public EngineServiceImpl(
      final MergeMiningCoordinator mergeCoordinator, final ProtocolContext protocolContext) {
    this.mergeCoordinator = mergeCoordinator;
    this.protocolContext = protocolContext;
    this.mergeContext = protocolContext.getConsensusContext(MergeContext.class);
  }

  @Override
  public PayloadStatus newPayload(
      final org.hyperledger.besu.plugin.data.BlockHeader header,
      final org.hyperledger.besu.plugin.data.BlockBody body) {
    chainUpdateLock.lock();
    try {
      return applyNewPayload(header, body);
    } finally {
      chainUpdateLock.unlock();
    }
  }

  private PayloadStatus applyNewPayload(
      final org.hyperledger.besu.plugin.data.BlockHeader header,
      final org.hyperledger.besu.plugin.data.BlockBody body) {
    final Block block = new Block((BlockHeader) header, (BlockBody) body);
    final Hash blockHash = block.getHash();

    if (protocolContext.getBlockchain().getBlockByHash(blockHash).isPresent()) {
      return valid(blockHash);
    }
    if (mergeCoordinator.isBadBlock(blockHash)) {
      return invalid(
          mergeCoordinator.getLatestValidHashOfBadBlock(blockHash), "block is known to be bad");
    }
    final Optional<BlockHeader> parent =
        protocolContext.getBlockchain().getBlockHeader(block.getHeader().getParentHash());
    if (parent.isEmpty()
        || !protocolContext
            .getWorldStateArchive()
            .isWorldStateAvailable(parent.get().getStateRoot(), parent.get().getHash())) {
      mergeCoordinator.appendNewPayloadToSync(block, Optional.empty());
      return new PayloadStatus(Status.SYNCING, Optional.empty(), Optional.empty());
    }

    mergeContext.fireNewPayloadEvent(block.getHeader());
    final BlockProcessingResult result = mergeCoordinator.rememberBlock(block);
    if (result.isSuccessful()) {
      return valid(blockHash);
    }
    if (result.isWorldStateUnavailable()) {
      return new PayloadStatus(Status.SYNCING, Optional.empty(), Optional.empty());
    }
    return invalid(
        mergeCoordinator.getLatestValidAncestor(block.getHeader().getParentHash()),
        result.errorMessage.orElse("block processing failed"));
  }

  @Override
  public ForkchoiceUpdatedResult forkchoiceUpdated(
      final Hash headBlockHash,
      final Hash safeBlockHash,
      final Hash finalizedBlockHash,
      final Optional<PayloadAttributes> payloadAttributes) {
    chainUpdateLock.lock();
    try {
      return applyForkchoiceUpdate(
          headBlockHash, safeBlockHash, finalizedBlockHash, payloadAttributes);
    } finally {
      chainUpdateLock.unlock();
    }
  }

  private ForkchoiceUpdatedResult applyForkchoiceUpdate(
      final Hash headBlockHash,
      final Hash safeBlockHash,
      final Hash finalizedBlockHash,
      final Optional<PayloadAttributes> payloadAttributes) {
    if (mergeCoordinator.isBadBlock(headBlockHash)
        || mergeCoordinator.checkAndMarkBadDescendant(headBlockHash)) {
      return noPayload(
          invalid(mergeCoordinator.getLatestValidHashOfBadBlock(headBlockHash), "bad head"));
    }

    mergeContext.fireNewUnverifiedForkchoiceEvent(headBlockHash, safeBlockHash, finalizedBlockHash);

    final Optional<BlockHeader> maybeNewHead =
        mergeCoordinator.getOrSyncHeadByHash(headBlockHash, finalizedBlockHash);
    if (maybeNewHead.isEmpty()) {
      return noPayload(new PayloadStatus(Status.SYNCING, Optional.empty(), Optional.empty()));
    }
    final BlockHeader newHead = maybeNewHead.get();
    if (!protocolContext
        .getWorldStateArchive()
        .isWorldStateAvailable(newHead.getStateRoot(), newHead.getHash())) {
      return noPayload(new PayloadStatus(Status.SYNCING, Optional.empty(), Optional.empty()));
    }

    final ForkchoiceResult result =
        mergeCoordinator.isAncestorOfFinalized(newHead)
            ? null
            : mergeCoordinator.updateForkChoice(newHead, finalizedBlockHash, safeBlockHash);
    if (result != null && result.shouldNotProceedToPayloadBuildProcess()) {
      final Status status =
          result.getStatus() == ForkchoiceResult.Status.INVALID ? Status.INVALID : Status.SYNCING;
      return noPayload(
          new PayloadStatus(status, result.getLatestValid(), result.getErrorMessage()));
    }

    if (result == null || payloadAttributes.isEmpty()) {
      return noPayload(valid(headBlockHash));
    }

    final PayloadAttributes attrs = payloadAttributes.get();
    final PayloadIdentifier payloadId =
        mergeCoordinator.preparePayload(
            new PreparePayloadArgsBuilder()
                .parentHeader(newHead)
                .timestamp(attrs.timestamp())
                .prevRandao(attrs.prevRandao())
                .feeRecipient(attrs.feeRecipient())
                .withdrawals(attrs.withdrawals().map(EngineServiceImpl::toWithdrawals))
                .parentBeaconBlockRoot(attrs.parentBeaconBlockRoot())
                .build());
    LOG.debug("Started payload {} on {}", payloadId.toHexString(), newHead.toLogString());
    return new ForkchoiceUpdatedResult(
        valid(headBlockHash), Optional.of(new PayloadId(payloadId.getAsBigInteger().longValue())));
  }

  @Override
  public Optional<BuiltPayload> getPayload(final PayloadId payloadId) {
    final PayloadIdentifier id = new PayloadIdentifier(payloadId.value());
    Optional<PayloadWrapper> payload = mergeContext.retrievePayloadById(id);
    mergeCoordinator.finalizeProposalById(id);
    if (payload.isPresent() && isEmpty(payload.get())) {
      mergeCoordinator.awaitCurrentBuildCompletion(id);
      payload = mergeContext.retrievePayloadById(id);
    }
    return payload.map(
        p -> {
          final Block block = p.blockWithReceipts().getBlock();
          return new BuiltPayload(block.getHeader(), block.getBody());
        });
  }

  private static boolean isEmpty(final PayloadWrapper payload) {
    return payload.blockWithReceipts().getBlock().getBody().getTransactions().isEmpty();
  }

  private static List<Withdrawal> toWithdrawals(
      final List<? extends org.hyperledger.besu.plugin.data.Withdrawal> withdrawals) {
    return withdrawals.stream()
        .map(
            w ->
                new Withdrawal(
                    w.getIndex(),
                    w.getValidatorIndex(),
                    w.getAddress(),
                    GWei.of(w.getAmount().getAsBigInteger())))
        .toList();
  }

  private static PayloadStatus valid(final Hash hash) {
    return new PayloadStatus(Status.VALID, Optional.of(hash), Optional.empty());
  }

  private static PayloadStatus invalid(final Optional<Hash> latestValid, final String error) {
    return new PayloadStatus(Status.INVALID, latestValid, Optional.of(error));
  }

  private static ForkchoiceUpdatedResult noPayload(final PayloadStatus status) {
    return new ForkchoiceUpdatedResult(status, Optional.empty());
  }
}
