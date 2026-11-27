package io.github.denfry.pangea.platform.paper;

import io.github.denfry.pangea.api.command.Permission;
import io.github.denfry.pangea.runtime.PangeaRuntime;
import io.github.denfry.pangea.runtime.command.BrigadierCompiler;
import io.github.denfry.pangea.runtime.command.CommandRegistry;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** The Pangea runtime as a Paper (and Folia) plugin. */
public final class PangeaPaperPlugin extends JavaPlugin {

    private PangeaRuntime runtime;
    private PaperPlayers players;

    @Override
    public void onEnable() {
        PaperPlatform platform = new PaperPlatform(this);
        runtime = new PangeaRuntime(platform);
        players = new PaperPlayers();
        getServer().getPluginManager().registerEvents(new PaperListener(runtime, players), this);

        BrigadierCompiler<CommandSourceStack> compiler = new BrigadierCompiler<>(
                new PaperSourceBridge(players), runtime::isEnabled, runtime.errors());
        // Fires after all plugins are enabled and again whenever Paper rebuilds its dispatcher, so
        // every Pangea command known by then is (re)registered. See 03-architecture.md §7.
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            for (CommandRegistry.Registered registered : runtime.commands().all()) {
                event.registrar().register(compiler.compile(registered),
                        registered.node().description().orElse(null));
            }
        });

        runtime.commands().onChange(this::registerPermissions);
        runtime.start();
        registerPermissions();
    }

    @Override
    public void onDisable() {
        if (runtime != null) {
            runtime.stop();
        }
    }

    /** Gives Bukkit the defaults Pangea plugins declared, so permission plugins and ops behave natively. */
    private void registerPermissions() {
        PluginManager manager = getServer().getPluginManager();
        for (Permission permission : runtime.commands().permissions()) {
            if (manager.getPermission(permission.node()) == null) {
                manager.addPermission(new org.bukkit.permissions.Permission(permission.node(),
                        switch (permission.fallback()) {
                            case EVERYONE -> PermissionDefault.TRUE;
                            case OPERATORS -> PermissionDefault.OP;
                            case NOBODY -> PermissionDefault.FALSE;
                        }));
            }
        }
    }
}
