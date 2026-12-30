package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.HexRegistries;
import io.github.artynova.mediaworks.casting.pattern.spell.great.OpAstralProjection;
import io.github.artynova.mediaworks.logic.projection.AstralProjectionServer;
import io.github.artynova.mediaworks.misc.ShulkerBoxMediaHolder;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.common.casting.actions.environment.OpGetMedia;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Mediaworks.ID)
public final class Mediaworks {
    public static final String ID = "mediaworks";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<ActionRegistryEntry> ACTIONS = DeferredRegister.create(HexRegistries.ACTION, ID);
    private static final DeferredRegister<IotaType<?>> IOTAS = DeferredRegister.create(HexRegistries.IOTA_TYPE, ID);


    public static final net.neoforged.neoforge.registries.DeferredItem<MagicCloak> CLOAK =
            ITEMS.registerItem("magic_cloak", props -> new MagicCloak(props.durability(432).rarity(Rarity.UNCOMMON)
                    .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD)
                            .setAsset(EquipmentAssets.LEATHER)
                            .setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).build())
                    .component(DataComponents.ENCHANTABLE, new Enchantable(25))));

    public Mediaworks(IEventBus bus) {
        ITEMS.register(bus);
        ACTIONS.register(bus);
        IOTAS.register(bus);
        Macula.register(bus);
        AstralProjectionServer.register(bus);
        bus.addListener(ShulkerBoxMediaHolder::register);
        NeoForge.EVENT_BUS.addListener(Reciprocation::afterDamage);
        NeoForge.EVENT_BUS.addListener(LegacyCloakImport::register);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().identifier().equals(Identifier.withDefaultNamespace("combat"))) event.accept(CLOAK.get());
        });
    }

    static {
        IOTAS.register("visage", () -> VisageIota.TYPE);
        register("astral_projection", "qdadwewewdadeadwddaaedqdeddew", HexDir.NORTH_WEST, OpAstralProjection.INSTANCE);
        register("astral_pos", "qaqqqqaq", HexDir.NORTH_EAST, OpAstralProjection.POSITION);
        register("astral_look", "waawaq", HexDir.NORTH_EAST, OpAstralProjection.LOOK);
        register("macula/add", "wddaaddw", HexDir.NORTH_WEST, MaculaActions.ADD);
        register("macula/clear", "awawa", HexDir.WEST, MaculaActions.CLEAR);
        register("macula/dimensions", "aawawaa", HexDir.NORTH_EAST, MaculaActions.DIMENSIONS);
        register("visage/text/unbounded", "aaqdwdwd", HexDir.NORTH_EAST, new TextVisageAction(false));
        register("visage/text/bounded", "aaqdwdwde", HexDir.NORTH_EAST, new TextVisageAction(true));
        // Keep the original Mediaworks ID. The base owns the ordinary drawing.
        register("get_media", "dde", HexDir.WEST, OpGetMedia.INSTANCE);
        register("get_entity_media", "ddew", HexDir.WEST, MediaActions.ENTITY);
        register("get_pos_media", "ddewa", HexDir.WEST, MediaActions.POSITION);
        register("cloak/read", "adda", HexDir.EAST, MediaActions.CLOAK);
    }

    private static void register(String id, String signature, HexDir dir, Action action) {
        ACTIONS.register(id, () -> new ActionRegistryEntry(HexPattern.fromAngleString(signature, dir), action));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }
}
