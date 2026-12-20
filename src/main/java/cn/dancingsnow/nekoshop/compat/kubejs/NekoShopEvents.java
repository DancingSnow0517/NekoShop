package cn.dancingsnow.nekoshop.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

public interface NekoShopEvents {
    EventGroup GROUP = EventGroup.of("NekoShopEvents");

    /**
     * NekoShopEvents.register(event => { ... })
     */
    EventHandler REGISTER = GROUP.server("register", () -> NekoShopRegisterEventJS.class);
}
