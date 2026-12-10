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

import org.hyperledger.besu.config.GenesisConfig;
import org.hyperledger.besu.plugin.services.GenesisConfigService;

import java.math.BigInteger;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.apache.tuweni.units.bigints.UInt256;

/** Gives plugins the genesis settings, and tracks which plugin-owned sections were claimed. */
public class GenesisConfigServiceImpl implements GenesisConfigService {
  private final Supplier<GenesisConfig> genesis;
  private final Set<String> claimed = ConcurrentHashMap.newKeySet();

  /**
   * Creates the service.
   *
   * @param genesis the genesis config, read when first asked for
   */
  public GenesisConfigServiceImpl(final Supplier<GenesisConfig> genesis) {
    this.genesis = genesis;
  }

  @Override
  public Optional<String> claimPluginConfig(final String name) {
    final String key = name.toLowerCase(Locale.ROOT);
    final Optional<String> section =
        Optional.ofNullable(genesis.get().getConfigOptions().getPluginConfigs().get(key));
    section.ifPresent(s -> claimed.add(key));
    return section;
  }

  @Override
  public BigInteger getGenesisDifficulty() {
    return UInt256.fromHexString(genesis.get().getDifficulty()).toBigInteger();
  }

  @Override
  public Optional<BigInteger> getTerminalTotalDifficulty() {
    return genesis.get().getConfigOptions().getTerminalTotalDifficulty().map(UInt256::toBigInteger);
  }

  /**
   * Fails when the genesis has a plugin-owned section no plugin claimed: the chain needs a plugin
   * this node does not run.
   *
   * @throws IllegalStateException naming the unclaimed sections
   */
  public void checkPluginConfigsClaimed() {
    final Map<String, String> sections = genesis.get().getConfigOptions().getPluginConfigs();
    final Set<String> unclaimed = new TreeSet<>(sections.keySet());
    unclaimed.removeAll(claimed);
    if (!unclaimed.isEmpty()) {
      throw new IllegalStateException(
          "The genesis config needs the plugin(s) "
              + unclaimed
              + " (config.plugins), which this node does not run: install and enable them");
    }
  }
}
