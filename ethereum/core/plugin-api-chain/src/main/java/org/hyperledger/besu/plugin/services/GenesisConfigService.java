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
package org.hyperledger.besu.plugin.services;

import org.hyperledger.besu.plugin.Unstable;

import java.math.BigInteger;
import java.util.Optional;

/**
 * The chain's genesis settings that a plugin needs, and the plugin-owned sections of the genesis
 * config.
 *
 * <p>A chain that depends on a plugin, such as an external consensus, puts that plugin's settings
 * in {@code config.plugins.<name>}. The plugin claims its section from {@code
 * beforeExternalServices()} on. A section no plugin claims means this node lacks a plugin the chain
 * needs, so the node refuses to start.
 */
@Unstable
public interface GenesisConfigService extends BesuService {

  /**
   * Claims a plugin-owned section of the genesis config.
   *
   * @param name the plugin name, case-insensitive
   * @return the section {@code config.plugins.<name>} as JSON, keys in lowercase, if the genesis
   *     has it
   * @throws IllegalStateException if called before the genesis config is read
   */
  Optional<String> claimPluginConfig(String name);

  /**
   * The difficulty of the genesis block.
   *
   * @return the difficulty
   */
  BigInteger getGenesisDifficulty();

  /**
   * The total difficulty at which the chain leaves its pre-merge consensus.
   *
   * @return the terminal total difficulty, if the genesis sets one
   */
  Optional<BigInteger> getTerminalTotalDifficulty();
}
