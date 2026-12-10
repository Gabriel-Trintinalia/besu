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

import org.hyperledger.besu.ethereum.p2p.network.ProtocolManager;
import org.hyperledger.besu.ethereum.p2p.rlpx.connections.PeerConnection;
import org.hyperledger.besu.ethereum.p2p.rlpx.wire.Capability;
import org.hyperledger.besu.ethereum.p2p.rlpx.wire.Message;
import org.hyperledger.besu.ethereum.p2p.rlpx.wire.SubProtocol;
import org.hyperledger.besu.ethereum.p2p.rlpx.wire.messages.DisconnectMessage.DisconnectReason;
import org.hyperledger.besu.plugin.services.p2p.SubProtocolService;

import java.util.ArrayList;
import java.util.List;

/** Collects the sub-protocols plugins register, for the node to add to its network. */
public class SubProtocolServiceImpl implements SubProtocolService {

  /**
   * A registered sub-protocol, with the protocol manager that hands its traffic to the plugin.
   *
   * @param subProtocol the sub-protocol
   * @param protocolManager its protocol manager
   */
  public record Registration(SubProtocol subProtocol, ProtocolManager protocolManager) {}

  private final List<Registration> registrations = new ArrayList<>();
  private boolean closed = false;

  /** Creates the service. */
  public SubProtocolServiceImpl() {}

  @Override
  public synchronized void registerSubProtocol(
      final org.hyperledger.besu.plugin.data.p2p.Capability capability,
      final int messageSpace,
      final SubProtocolHandler handler) {
    if (closed) {
      throw new IllegalStateException(
          "Sub-protocols must be registered during plugin registration");
    }
    final Capability wireCapability =
        Capability.create(capability.getName(), capability.getVersion());
    registrations.add(
        new Registration(
            new PluginSubProtocol(capability.getName(), messageSpace),
            new PluginProtocolManager(wireCapability, handler)));
  }

  /**
   * Returns the registered sub-protocols and closes registration.
   *
   * @return the registrations
   */
  public synchronized List<Registration> takeRegistrations() {
    closed = true;
    return List.copyOf(registrations);
  }

  private record PluginSubProtocol(String name, int messageSpace) implements SubProtocol {
    @Override
    public String getName() {
      return name;
    }

    @Override
    public int messageSpace(final int protocolVersion) {
      return messageSpace;
    }

    @Override
    public boolean isValidMessageCode(final int protocolVersion, final int code) {
      return code >= 0 && code < messageSpace;
    }

    @Override
    public String messageName(final int protocolVersion, final int code) {
      return isValidMessageCode(protocolVersion, code) ? name + "-" + code : INVALID_MESSAGE_NAME;
    }
  }

  private record PluginProtocolManager(Capability capability, SubProtocolHandler handler)
      implements ProtocolManager {
    @Override
    public String getSupportedProtocol() {
      return capability.getName();
    }

    @Override
    public List<Capability> getSupportedCapabilities() {
      return List.of(capability);
    }

    @Override
    public void stop() {}

    @Override
    public void awaitStop() {}

    @Override
    public void processMessage(final Capability cap, final Message message) {
      handler.onMessage(cap, message);
    }

    @Override
    public void handleNewConnection(final PeerConnection peerConnection) {
      handler.onConnect(peerConnection);
    }

    @Override
    public void handleDisconnect(
        final PeerConnection peerConnection,
        final DisconnectReason disconnectReason,
        final boolean initiatedByPeer) {
      handler.onDisconnect(peerConnection);
    }

    @Override
    public int getHighestProtocolVersion() {
      return capability.getVersion();
    }
  }
}
