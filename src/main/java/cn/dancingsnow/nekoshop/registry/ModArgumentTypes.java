package cn.dancingsnow.nekoshop.registry;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.command.AccountTargetArgument;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModArgumentTypes {
    public static final DeferredRegister<ArgumentTypeInfo<?, ?>> ARGUMENT_TYPES =
            DeferredRegister.create(Registries.COMMAND_ARGUMENT_TYPE, NekoShop.MOD_ID);

    public static final RegistryObject<SingletonArgumentInfo<AccountTargetArgument>> ACCOUNT_TARGET =
            ARGUMENT_TYPES.register("account_target", () ->
                    ArgumentTypeInfos.registerByClass(
                            AccountTargetArgument.class,
                            SingletonArgumentInfo.contextFree(AccountTargetArgument::account)
                    ));

    public static void register(IEventBus modBus) {
        ARGUMENT_TYPES.register(modBus);
    }

    private ModArgumentTypes() {
    }
}
