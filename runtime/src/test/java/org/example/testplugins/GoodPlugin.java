package org.example.testplugins;

import io.github.denfry.pangea.api.PangeaPlugin;
import io.github.denfry.pangea.api.PluginContext;
import io.github.denfry.pangea.api.PluginLogger;
import io.github.denfry.pangea.api.command.CommandNode;

/** Packed into a jar by the tests; must only use the Pangea API. */
public final class GoodPlugin implements PangeaPlugin {

    private PluginLogger logger;

    @Override
    public void enable(PluginContext context) {
        logger = context.logger();
        context.commands().register(CommandNode.literal("good").executes(ctx -> {}));
        context.scheduler().global().every(() -> {}, 1, 20);
        logger.info("enabled");
    }

    @Override
    public void disable() {
        logger.info("disabled");
    }
}
