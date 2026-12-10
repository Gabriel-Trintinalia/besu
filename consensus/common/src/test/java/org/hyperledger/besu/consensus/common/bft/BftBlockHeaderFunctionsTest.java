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
package org.hyperledger.besu.consensus.common.bft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.hyperledger.besu.datatypes.Hash;
import org.hyperledger.besu.ethereum.core.BlockHeader;
import org.hyperledger.besu.ethereum.core.BlockHeaderTestFixture;
import org.hyperledger.besu.ethereum.core.Difficulty;
import org.hyperledger.besu.ethereum.mainnet.MainnetBlockHeaderFunctions;

import java.util.function.Function;

import org.apache.tuweni.bytes.Bytes;
import org.junit.jupiter.api.Test;

class BftBlockHeaderFunctionsTest {

  @Test
  void hashesAProofOfStakeHeaderAfterAMergeTransitionAsAPlainHeader() {
    @SuppressWarnings("unchecked")
    final Function<BlockHeader, Hash> bftHash = mock(Function.class);
    final BftBlockHeaderFunctions functions =
        new BftBlockHeaderFunctions(bftHash, mock(BftExtraDataCodec.class));
    // proof of stake extra data is not BFT extra data
    final BlockHeader header =
        new BlockHeaderTestFixture()
            .difficulty(Difficulty.ZERO)
            .extraData(Bytes.wrap("besu 26.12".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
            .buildHeader();

    assertThat(functions.hash(header)).isEqualTo(MainnetBlockHeaderFunctions.createHash(header));
    verifyNoInteractions(bftHash);
  }

  @Test
  void hashesABftHeaderWithTheBftHash() {
    final Hash bftHash = Hash.hash(Bytes.of(1));
    final BftBlockHeaderFunctions functions =
        new BftBlockHeaderFunctions(h -> bftHash, mock(BftExtraDataCodec.class));
    final BlockHeader header =
        new BlockHeaderTestFixture().difficulty(Difficulty.ONE).buildHeader();

    assertThat(functions.hash(header)).isEqualTo(bftHash);
  }
}
