package io.github.denfry.pangea.runtime.event;

import io.github.denfry.pangea.api.event.PlayerJoinEvent;
import io.github.denfry.pangea.api.event.PlayerQuitEvent;
import io.github.denfry.pangea.api.proxy.ProxyJoinEvent;
import io.github.denfry.pangea.api.proxy.ProxyPlayer;
import io.github.denfry.pangea.api.world.ServerPlayer;
import java.util.Objects;

/** Event implementations shared by all adapters. */
public final class PlayerEvents {

    private PlayerEvents() {}

    public record Join(ServerPlayer player) implements PlayerJoinEvent {
        public Join {
            Objects.requireNonNull(player, "player");
        }
    }

    public record Quit(ServerPlayer player) implements PlayerQuitEvent {
        public Quit {
            Objects.requireNonNull(player, "player");
        }
    }

    public record ProxyJoin(ProxyPlayer player) implements ProxyJoinEvent {
        public ProxyJoin {
            Objects.requireNonNull(player, "player");
        }
    }
}
