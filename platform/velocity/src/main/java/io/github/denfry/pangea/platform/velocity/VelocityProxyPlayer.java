package io.github.denfry.pangea.platform.velocity;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import io.github.denfry.pangea.api.proxy.ProxyPlayer;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;

/** A Velocity player. Velocity keeps one player object for the whole connection, across server switches. */
final class VelocityProxyPlayer implements ProxyPlayer, ForwardingAudience.Single {

    private final ProxyServer proxy;
    private final Player player;
    private final VelocityPermissions permissions;

    VelocityProxyPlayer(ProxyServer proxy, Player player, VelocityPermissions permissions) {
        this.proxy = proxy;
        this.player = player;
        this.permissions = permissions;
    }

    @Override
    public Audience audience() {
        return player;
    }

    @Override
    public UUID uuid() {
        return player.getUniqueId();
    }

    @Override
    public String name() {
        return player.getUsername();
    }

    @Override
    public boolean hasPermission(String node) {
        return permissions.check(player, node);
    }

    @Override
    public Optional<String> currentServer() {
        return player.getCurrentServer().map(connection -> connection.getServerInfo().getName());
    }

    @Override
    public CompletableFuture<Boolean> connect(String server) {
        Optional<RegisteredServer> target = proxy.getServer(server);
        if (target.isEmpty() || !player.isActive()) {
            return CompletableFuture.completedFuture(false);
        }
        return player.createConnectionRequest(target.get()).connect()
                .thenApply(result -> result.isSuccessful())
                .exceptionally(failure -> false);
    }

    @Override
    public String toString() {
        return "VelocityProxyPlayer[" + player.getUsername() + "]";
    }
}
