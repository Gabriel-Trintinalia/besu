/*
 * Copyright contributors to Hyperledger Besu.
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.hyperledger.besu.config.GenesisConfig;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;

class GenesisConfigServiceImplTest {

  private static GenesisConfigServiceImpl service(final String config) {
    final GenesisConfig genesis =
        GenesisConfig.fromConfig("{\"config\": " + config + ", \"difficulty\": \"0x1\"}");
    return new GenesisConfigServiceImpl(() -> genesis);
  }

  @Test
  void givesTheSectionWithLowercaseKeys() {
    final GenesisConfigServiceImpl service =
        service("{\"plugins\": {\"QBFT-Engine\": {\"startBlock\": 20}}}");

    assertThat(service.claimPluginConfig("qbft-engine")).contains("{\"startblock\":20}");
    assertThat(service.claimPluginConfig("other")).isEmpty();
  }

  @Test
  void refusesAnUnclaimedSection() {
    final GenesisConfigServiceImpl service =
        service("{\"plugins\": {\"qbft-engine\": {}, \"other\": {}}}");
    service.claimPluginConfig("QBFT-ENGINE");

    assertThatThrownBy(service::checkPluginConfigsClaimed)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("[other]");
  }

  @Test
  void acceptsAChainWithoutPluginSections() {
    assertThatCode(() -> service("{}").checkPluginConfigsClaimed()).doesNotThrowAnyException();
  }

  @Test
  void givesTheDifficulties() {
    final GenesisConfigServiceImpl service = service("{\"terminalTotalDifficulty\": 20}");

    assertThat(service.getGenesisDifficulty()).isEqualTo(BigInteger.ONE);
    assertThat(service.getTerminalTotalDifficulty()).contains(BigInteger.valueOf(20));
    assertThat(service("{}").getTerminalTotalDifficulty()).isEmpty();
  }
}
