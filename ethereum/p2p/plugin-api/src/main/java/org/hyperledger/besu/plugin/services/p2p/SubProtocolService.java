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
package org.hyperledger.besu.plugin.services.p2p;

import org.hyperledger.besu.plugin.Unstable;
import org.hyperledger.besu.plugin.data.p2p.Capability;
import org.hyperledger.besu.plugin.data.p2p.Message;
import org.hyperledger.besu.plugin.data.p2p.PeerConnection;
import org.hyperledger.besu.plugin.services.BesuService;

/**
 * Lets a plugin add its own devp2p sub-protocol, such as a consensus protocol, next to eth and
 * snap.
 *
 * <p>The node fixes its sub-protocols when it is built, so plugins register during {@code
 * register()}. Messages are sent with {@link P2PService#send}, using the capability name as the
 * protocol.
 */
@Unstable
public interface SubProtocolService extends BesuService {

  /** Receives the traffic of a plugin sub-protocol. */
  interface SubProtocolHandler {

    /**
     * Called for each message received on the sub-protocol.
     *
     * @param capability the capability the message was received on
     * @param message the message
     */
    void onMessage(Capability capability, Message message);

    /**
     * Called when a peer that agreed on the sub-protocol connects.
     *
     * @param connection the connection
     */
    void onConnect(PeerConnection connection);

    /**
     * Called when a peer that agreed on the sub-protocol disconnects.
     *
     * @param connection the connection
     */
    void onDisconnect(PeerConnection connection);
  }

  /**
   * Registers a sub-protocol, advertised to every peer.
   *
   * @param capability the protocol name and version
   * @param messageSpace the number of message codes, valid codes being 0 to messageSpace - 1
   * @param handler receives the protocol's messages and connection events
   * @throws IllegalStateException if called after plugin registration
   */
  void registerSubProtocol(Capability capability, int messageSpace, SubProtocolHandler handler);
}
