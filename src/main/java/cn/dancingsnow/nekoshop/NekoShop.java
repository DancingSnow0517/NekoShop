package cn.dancingsnow.nekoshop;

import cn.dancingsnow.nekoshop.client.ShopClientEvents;
import cn.dancingsnow.nekoshop.client.ShopTerminalClientExtensions;
import cn.dancingsnow.nekoshop.command.NekoShopCommands;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.economy.PlayerShopCapability;
import cn.dancingsnow.nekoshop.network.NekoShopNetwork;
import cn.dancingsnow.nekoshop.network.ClientboundSyncShopDataPacket;
import cn.dancingsnow.nekoshop.registry.ModArgumentTypes;
import cn.dancingsnow.nekoshop.registry.ModCreativeTabs;
import cn.dancingsnow.nekoshop.registry.ModItems;
import cn.dancingsnow.nekoshop.registry.ModSounds;
import cn.dancingsnow.nekoshop.ui.ShopUIFactory;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.forgespi.locating.IModFile;
import net.minecraftforge.resource.PathPackResources;

import java.nio.file.Files;
import java.nio.file.Path;

@Mod(NekoShop.MOD_ID)
public class NekoShop {
    public static final String MOD_ID = "nekoshop";

    public NekoShop(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();

        context.registerConfig(ModConfig.Type.SERVER, NekoShopConfig.SERVER_SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, NekoShopConfig.CLIENT_SPEC);
        ModItems.register(modBus);
        ModCreativeTabs.register(modBus);
        ModArgumentTypes.register(modBus);
        ModSounds.register(modBus);

        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onClientSetup);
        modBus.addListener(this::onAddPackFinders);
        modBus.addListener(PlayerShopCapability::onRegisterCapabilities);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ShopClientEvents.registerModBus(modBus));

        MinecraftForge.EVENT_BUS.addGenericListener(Entity.class, PlayerShopCapability::onAttachCapabilities);
        MinecraftForge.EVENT_BUS.addListener(PlayerShopCapability::onPlayerClone);
        MinecraftForge.EVENT_BUS.addListener(this::onAddReloadListeners);
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onDatapackSync);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);

        ModIntegrations.initEarly();
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            NekoShopNetwork.register();
            ShopUIFactory.register();
            ModIntegrations.initCommon();
        });
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            ShopTerminalClientExtensions.registerClientEvents();
            ShopClientEvents.registerForgeBus();
            ModIntegrations.initClient();
        }));
    }

    private void onAddPackFinders(AddPackFindersEvent event) {
        if (FMLLoader.isProduction()) {
            return;
        }
        PackType packType = event.getPackType();
        if (packType != PackType.SERVER_DATA && packType != PackType.CLIENT_RESOURCES) {
            return;
        }
        var modFileInfo = ModList.get().getModFileById(MOD_ID);
        if (modFileInfo == null) {
            return;
        }
        IModFile modFile = modFileInfo.getFile();
        Path packPath = modFile.findResource("packs/dev_examples");
        if (!Files.exists(packPath)) {
            return;
        }
        String packId = MOD_ID + ":dev_examples";
        Component title = Component.literal("NekoShop Dev Examples");
        event.addRepositorySource(consumer -> {
            Pack pack = Pack.readMetaAndCreate(
                    packId,
                    title,
                    true,
                    id -> new PathPackResources(id, true, packPath),
                    packType,
                    Pack.Position.TOP,
                    PackSource.BUILT_IN
            );
            if (pack != null) {
                consumer.accept(pack);
            }
        });
    }

    private void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(ShopDataManager.get());
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        NekoShopCommands.register(event.getDispatcher());
    }

    private void onDatapackSync(OnDatapackSyncEvent event) {
        ClientboundSyncShopDataPacket packet = ClientboundSyncShopDataPacket.fromCurrentServerData();
        ServerPlayer target = event.getPlayer();
        if (target != null) {
            NekoShopNetwork.sendToPlayer(target, packet);
        } else {
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                NekoShopNetwork.sendToPlayer(player, packet);
            }
        }
    }

    private void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer && serverPlayer.server != null) {
            PlayerShopCapability.onPlayerLoggedIn(serverPlayer);
        }
    }
}
