package io.github.denfry.pangea.api.proxy;

import io.github.denfry.pangea.api.event.Event;

/**
 * A player joined the network: logged in to the proxy and reached their first backend server, so
 * messages sent now arrive. Runs on a proxy thread; there is no game context on a proxy.
 */
public interface ProxyJoinEvent extends Event {
    ProxyPlayer player();
}
