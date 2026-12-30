package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.mod.HexConfig;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder;
import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.lib.hex.HexActions;
import com.mojang.authlib.GameProfile;
import com.klikli_dev.modonomicon.data.BookDataManager;
import io.github.artynova.mediaworks.MagicCloak;
import io.github.artynova.mediaworks.Macula;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import io.github.artynova.mediaworks.Mediaworks;
import io.github.artynova.mediaworks.VisageIota;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.fml.ModList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

@Mod("mediaworks_acceptance")
public final class MediaworksAcceptance {
    private static final Logger LOG = LoggerFactory.getLogger(MediaworksAcceptance.class);
    private static final BlockPos STORAGE = new BlockPos(6, 82, 6);
    private static final BlockPos RETALIATION = STORAGE.north(2);
    private static final long FUND = 12_000_000;
    private ServerPlayer player;
    private boolean restoring;
    private int tint;
    private long shieldCost;

    public MediaworksAcceptance() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            var world = event.getServer().overworld();
            world.setChunkForced(0, 0, true);
            world.getChunk(0, 0);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            var server = event.getServer();
            int tick = server.getTickCount();
            if (tick != 25 && tick != 31 && tick != 58 && tick != 84) return;
            try {
                var profile = FMLPaths.GAMEDIR.get().getFileName().toString();
                if (profile.contains("macula-state")) {
                    verifyMacula(server.overworld(), tick);
                    return;
                }
                if (profile.contains("text-visage")) {
                    if (tick == 25) verifyVisage(server.overworld());
                    return;
                }
                if (profile.contains("acquisition")) {
                    if (tick == 25) verifyAcquisition(server.overworld());
                    return;
                }
                if (profile.contains("reciprocation")) {
                    verifyReciprocation(server.overworld(), tick);
                    return;
                }
                if (tick == 25) prepare(server.overworld());
                else if (tick == 31) verifyEquippedAndShield(server.overworld());
                else if (tick == 58) verifyExhausted(server.overworld());
                else complete(server.overworld());
            } catch (Throwable e) {
                LOG.error("MEDIAWORKS ACCEPTANCE FAIL", e);
                server.halt(false);
            }
        });
    }

    private static void check(boolean success, String reason) {
        if (!success) throw new AssertionError(reason);
    }

    @SuppressWarnings("unchecked")
    private static ActionRegistryEntry action(String path) {
        var registry = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        return registry.getValue(Identifier.fromNamespaceAndPath("mediaworks", path));
    }

    private Iota cast(ActionRegistryEntry action, Iota... arguments) {
        var stack = castStack(action, true, arguments);
        return stack.isEmpty() ? new NullIota() : stack.getLast();
    }

    private TreeList<Iota> castStack(ActionRegistryEntry action, boolean success, Iota... arguments) {
        var image = new CastingImage(TreeList.from(List.of(arguments)), 0, TreeList.empty(), false, false, 0, Map.of());
        var vm = new CastingVM(image, new StaffCastEnv(player, InteractionHand.MAIN_HAND));
        var resolution = vm.queueExecuteAndWrapIota(new PatternIota(action.prototype()), player.level()).getResolutionType();
        check(resolution.getSuccess() == success, "registered pattern " + action.prototype() + " resolved " + resolution);
        return vm.getImage().getStack();
    }

    private void verifyMacula(ServerLevel world, int tick) throws Exception {
        var profile = FMLPaths.GAMEDIR.get();
        var saved = profile.resolve("macula-player.dat");
        var origin = new Vec3Iota(new Vec3(15.6, 31.3, -2.7));
        if (tick == 25) {
            restoring = Files.exists(saved);
            startPlayer(world);
            if (Boolean.getBoolean("mediaworks.macula_guides")) verifyMaculaGuides(world);
            if (restoring) {
                player.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(),
                        NbtIo.readCompressed(saved, NbtAccounter.unlimitedHeap())));
                check(Macula.visible(player, world.getGameTime()).size() == 1,
                        "second JVM restores the real player attachment with its sole lasting visage");
            } else {
                var dims = castStack(action("macula/dimensions"), true);
                check(dims.sameElements(List.of(new DoubleIota(480), new DoubleIota(270))),
                        "real dimensions action returns original defaults before a client supplies viewport");
                var visage = cast(action("visage/text/unbounded"), new DoubleIota(41));
                var paid = media();
                cast(action("macula/add"), origin, visage);
                cast(action("macula/add"), origin, visage, new DoubleIota(1));
                check(paid - media() == 2 * (MediaConstants.DUST_UNIT / 100),
                        "native lasting and fleeting additions each cost the original hundredth of dust");
            }
        } else if (tick == 31) {
            var layers = Macula.visible(player, world.getGameTime());
            var viewer = new ServerPlayer(world.getServer(), world, new GameProfile(new UUID(701, 18), "OtherMediaworks"),
                    ClientInformation.createDefault());
            check(Macula.visible(viewer, world.getGameTime()).isEmpty(), "Macula contents belong only to the casting player");
            var lasting = layers.getFirst();
            check(layers.size() == (restoring ? 1 : 2) && lasting.end() == -1
                    && lasting.origin().equals(new BlockPos(16, 31, -3)),
                    "HUD position rounds correctly and preserves both original lifetime variants");
        } else if (tick == 58) {
            check(Macula.visible(player, world.getGameTime()).size() == 1, "expired fleeting visage is gone");
            if (!restoring) {
                var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
                player.saveWithoutId(output);
                NbtIo.writeCompressed(output.buildResult(), saved);
            }
            long paid = media();
            cast(action("macula/clear"));
            check(Macula.visible(player, world.getGameTime()).isEmpty()
                    && paid - media() == MediaConstants.DUST_UNIT / 100, "original erasure clears and charges once");
            var visage = cast(action("visage/text/unbounded"), new DoubleIota(42));
            paid = media();
            castStack(action("macula/add"), false, origin, visage, new DoubleIota(1201));
            check(player.hasEffect(MobEffects.BLINDNESS) && media() == paid,
                    "duration cap executes the original Black Eye without charging for a denied etch");
            player.removeEffect(MobEffects.BLINDNESS);
            for (int index = 0; index < 32; index++) cast(action("macula/add"), origin, visage);
            check(Macula.visible(player, world.getGameTime()).size() == 32, "all 32 original visage slots are available");
            paid = media();
            castStack(action("macula/add"), false, origin, visage);
            check(player.hasEffect(MobEffects.BLINDNESS) && Macula.visible(player, world.getGameTime()).isEmpty()
                    && media() == paid, "the 33rd etch applies Black Eye, clears content and charges nothing");
        } else {
            LOG.info(restoring ? "MEDIAWORKS MACULA RESTART PASS" : "MEDIAWORKS MACULA CAPTURE PASS");
            Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
            world.getServer().halt(false);
        }
    }

    private static void verifyMaculaGuides(ServerLevel world) {
        var manager = BookDataManager.get();
        manager.tryBuildBooks(world);
        var book = manager.getBook(Identifier.parse("hexcasting:thehexbook"));
        var category = "hexcasting:patterns/macula/";
        var concepts = book.getEntry(Identifier.parse(category + "mediaworks_macula_concepts"));
        var etching = book.getEntry(Identifier.parse(category + "mediaworks_macula_patterns"));
        var eye = book.getEntry(Identifier.parse(category + "mediaworks_black_eye"));
        var text = book.getEntry(Identifier.parse(category + "mediaworks_text_visages"));
        check(!book.hasBuildFailed() && book.getEntry(Identifier.parse("hexcasting:patterns/category_macula")) != null
                && concepts != null && concepts.getPages().size() == 4
                && etching != null && etching.getPages().size() == 3
                && eye != null && eye.getPages().size() == 1
                && text != null && text.getPages().size() == 3, "the original Macula category and its 11 pages load");
        check(concepts.getPageNumberForId("mediaworks:visages") == 1
                && concepts.getPageNumberForId("mediaworks:macula_space") == 2, "the original concept cross-link anchors resolve");
        var names = List.of("add", "clear", "dimensions");
        for (int index = 0; index < names.size(); index++) {
            String path = "macula/" + names.get(index);
            check(etching.getPageNumberForId("mediaworks:" + path) == index && action(path) != null,
                    "the original native Macula action resolves " + path);
        }
        check(text.getPageNumberForId("mediaworks:visage/text/unbounded") == 1 && action("visage/text/unbounded") != null
                && text.getPageNumberForId("mediaworks:visage/text/bounded") == 2 && action("visage/text/bounded") != null,
                "both original Visage drawing anchors name registered actions");
        LOG.info("MEDIAWORKS MACULA GUIDE PASS");
    }

    private void verifyVisage(ServerLevel world) throws Exception {
        var profile = FMLPaths.GAMEDIR.get();
        var marker = profile.resolve("visage-captured.txt");
        boolean restart = Files.exists(marker);
        startPlayer(world);
        var input = new DoubleIota(42);
        var unbounded = (VisageIota) cast(action("visage/text/unbounded"), input);
        check(unbounded.width() == VisageIota.UNBOUNDED && unbounded.height() == VisageIota.UNBOUNDED
                && unbounded.text().equals(input.display()), "original unbounded text captures rendered base iota display");
        var bounded = (VisageIota) cast(action("visage/text/bounded"), new DoubleIota(20.6), new DoubleIota(12.4), input);
        check(bounded.width() == 21 && bounded.height() == 12 && bounded.text().equals(input.display()),
                "bounded visage applies the original rounding and preserves display style");

        boolean paired = ModList.get().isLoaded("moreiotas");
        check(paired == profile.getFileName().toString().contains("paired"), "exact provider presence matches the fixture");
        if (Boolean.getBoolean("mediaworks.string_guide")) {
            var manager = BookDataManager.get();
            manager.tryBuildBooks(world);
            var book = manager.getBook(Identifier.parse("hexcasting:thehexbook"));
            var entry = book.getEntry(Identifier.parse("hexcasting:interop/mediaworks_mediaworks_moreiotas"));
            check(!book.hasBuildFailed() && (paired ? entry != null && entry.getPages().size() == 2 : entry == null)
                    && book.getEntry(Identifier.parse("hexcasting:patterns/macula/mediaworks_text_visages")) != null,
                    "the two formatting pages load only with MoreIotas and ordinary Text Visages stay available");
        }
        if (paired) {
            var value = StringVisageProbe.input();
            var formatted = (VisageIota) cast(action("visage/text/unbounded"), value);
            check(formatted.text().getString().equals("§aArchive &0mark") && !formatted.text().equals(value.display()),
                    "actual MoreIotas StringIota captures literal payload and original formatting escapes");
            unbounded = formatted;
        }
        var item = new ItemStack(HexItems.FOCUS.get());
        check(HexAPI.instance().findIotaHolder(item).writeIota(unbounded, false), "native focus stores actual original visage type");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
        try {
            ItemStack.STREAM_CODEC.encode(buffer, item);
            var read = HexAPI.instance().findIotaHolder(ItemStack.STREAM_CODEC.decode(buffer)).readIota();
            check(Iota.tolerates(read, unbounded) && buffer.readableBytes() == 0, "native focus wire round-trip keeps typed text");
        } finally {
            buffer.release();
        }

        if (restart) {
            var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
            check(Iota.tolerates(HexAPI.instance().findIotaHolder(chest.getItem(0)).readIota(), unbounded)
                    && Iota.tolerates(HexAPI.instance().findIotaHolder(chest.getItem(1)).readIota(), bounded),
                    "new JVM recovers original unbounded and bounded visages with their native components");
        } else {
            var boundsFocus = new ItemStack(HexItems.FOCUS.get());
            check(HexAPI.instance().findIotaHolder(boundsFocus).writeIota(bounded, false), "native focus saves bounded visage");
            world.setBlockAndUpdate(STORAGE, Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
            chest.setItem(0, item);
            chest.setItem(1, boundsFocus);
            Files.writeString(marker, "native bounded and unbounded Visage iotas");
        }
        LOG.info(restart ? "MEDIAWORKS VISAGE RESTART PASS" : "MEDIAWORKS VISAGE CAPTURE PASS");
        Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
        world.getServer().halt(false);
    }

    private static final class StringVisageProbe {
        static Iota input() {
            return ram.talia.moreiotas.api.casting.iota.StringIota.makeUnchecked("&aArchive &0mark");
        }
    }

    private void verifyAcquisition(ServerLevel world) throws Exception {
        var profile = FMLPaths.GAMEDIR.get();
        var marker = profile.resolve("loot-captured.txt");
        boolean restart = Files.exists(marker);
        var chestLoot = world.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.ANCIENT_CITY);
        var dungeonLoot = world.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        var params = new LootParams.Builder(world).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(STORAGE))
                .create(LootContextParamSets.CHEST);
        var colors = new HashSet<Integer>();
        var enchants = List.of(enchantment(world, "reciprocation"), enchantment(world, "media_shield"),
                enchantment(world, "locale_magnification"));
        var found = new HashSet<Holder<Enchantment>>();
        long realChestSeed = 0;
        for (long seed = 1; seed <= 256; seed++) {
            for (var loot : chestLoot.getRandomItems(params, RandomSource.create(seed))) {
                if (loot.is(Mediaworks.CLOAK.get())) {
                    colors.add(MagicCloak.tint(loot));
                    if (realChestSeed == 0) realChestSeed = seed;
                }
                if (loot.is(Items.ENCHANTED_BOOK)) {
                    var stored = loot.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
                    for (var candidate : enchants) if (stored.getLevel(candidate) > 0) found.add(candidate);
                }
            }
            check(dungeonLoot.getRandomItems(params, RandomSource.create(seed)).stream()
                    .noneMatch(stack -> stack.is(Mediaworks.CLOAK.get())), "unrelated chest never receives the cloak");
        }
        check(colors.equals(Set.of(0xff000000 | MagicCloak.DEFAULT_COLOR, 0xff000000 | 4346650,
                0xff000000 | 5016222, 0xff000000 | 8863803)) && found.containsAll(enchants),
                "actual ancient city loot includes all four original cloak colors and all three original enchantments");
        check(realChestSeed != 0, "native loot produced an actual cloak seed");

        if (!restart) {
            world.setBlockAndUpdate(STORAGE, Blocks.CHEST.defaultBlockState());
            var nativeChest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
            nativeChest.setLootTable(BuiltInLootTables.ANCIENT_CITY);
            nativeChest.setLootTableSeed(realChestSeed);
            nativeChest.setChanged();
            Files.writeString(marker, Long.toString(realChestSeed));
        } else {
            var nativeChest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
            check(nativeChest.getLootTable() == BuiltInLootTables.ANCIENT_CITY
                    && nativeChest.getLootTableSeed() == Long.parseLong(Files.readString(marker)),
                    "second JVM recovered the pending native ancient city loot table and seed");
            nativeChest.unpackLootTable(null);
            boolean foundCloak = false;
            for (int slot = 0; slot < nativeChest.getContainerSize(); slot++) {
                foundCloak |= nativeChest.getItem(slot).is(Mediaworks.CLOAK.get());
            }
            check(foundCloak, "native pending ancient city chest generates an actual cloak on open");
        }
        LOG.info(restart ? "MEDIAWORKS ACQUISITION RESTART PASS" : "MEDIAWORKS ACQUISITION CAPTURE PASS");
        Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
        world.getServer().halt(false);
    }

    private void verifyReciprocation(ServerLevel world, int tick) throws Exception {
        var profile = FMLPaths.GAMEDIR.get();
        var marker = profile.resolve("reciprocation-captured.txt");
        var enchantment = enchantment(world, "reciprocation");
        if (tick == 25) {
            restoring = Files.exists(marker);
            startPlayer(world);
            ItemStack cloak;
            if (restoring) {
                cloak = ((ChestBlockEntity) world.getBlockEntity(STORAGE)).getItem(0).copy();
                check(cloak.getEnchantmentLevel(enchantment) == 1
                        && HexAPI.instance().findIotaHolder(cloak).readIota() instanceof ListIota,
                        "restored cloak contains original enchantment and native retaliation program");
            } else {
                cloak = anvil(new ItemStack(Mediaworks.CLOAK.get()), enchantment, 1);
                check(cloak.is(Mediaworks.CLOAK.get()), "real anvil applies Reciprocation to the cloak");
                var program = new ListIota(List.of(new PatternIota(HexActions.ESCAPE.value().prototype()),
                        new Vec3Iota(Vec3.atCenterOf(RETALIATION)),
                        new PatternIota(HexActions.CONJURE_BLOCK.value().prototype())));
                player.setItemInHand(InteractionHand.OFF_HAND, cloak);
                cast(HexActions.WRITE.value(), program);
                world.setBlockAndUpdate(STORAGE, Blocks.CHEST.defaultBlockState());
                ((ChestBlockEntity) world.getBlockEntity(STORAGE)).setItem(0, cloak.copy());
            }
            player.setItemInHand(InteractionHand.OFF_HAND, cloak);
            check(cloak.use(world, player, InteractionHand.OFF_HAND).consumesAction(),
                    "reciprocation cloak equips through native gameplay");
            world.setBlockAndUpdate(RETALIATION, Blocks.AIR.defaultBlockState());
        } else if (tick == 31) {
            var before = media();
            check(player.hurtServer(world, player.damageSources().cactus(), 2)
                    && world.getBlockState(RETALIATION).is(HexBlocks.CONJURED_BLOCK.get())
                    && before - media() == MediaConstants.DUST_UNIT,
                    "one real incoming hit runs one real stored Hex and pays native media");
            check(!player.hurtServer(world, player.damageSources().cactus(), 2)
                    && before - media() == MediaConstants.DUST_UNIT,
                    "a second hit rejected by native damage cooldown cannot trigger another cast");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            world.setBlockAndUpdate(RETALIATION, Blocks.AIR.defaultBlockState());
        } else if (tick == 58) {
            var before = media();
            check(player.hurtServer(world, player.damageSources().cactus(), 2)
                    && world.getBlockState(RETALIATION).isAir() && media() == before,
                    "incoming damage without an equipped cloak creates no world mutation or charge");
        } else {
            if (!restoring) Files.writeString(marker, "native paid Reciprocation");
            LOG.info(restoring ? "MEDIAWORKS RECIPROCATION RESTART PASS" : "MEDIAWORKS RECIPROCATION CAPTURE PASS");
            Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
            world.getServer().halt(false);
        }
    }

    private void startPlayer(ServerLevel world) {
        player = new ServerPlayer(world.getServer(), world, new GameProfile(new UUID(701, 17), "MediaworksProbe"),
                ClientInformation.createDefault());
        player.connection = FakePlayerFactory.getMinecraft(world).connection;
        player.connection.markClientLoaded();
        player.setPos(Vec3.atBottomCenterOf(STORAGE.west(2)));
        world.addNewPlayer(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), FUND, FUND));
    }

    private void prepare(ServerLevel world) {
        restoring = Files.exists(FMLPaths.GAMEDIR.get().resolve("captured.txt"));
        startPlayer(world);
        check(cast(action("cloak/read")) instanceof NullIota, "original equipped read returns Null without a cloak");

        ItemStack cloak;
        if (!restoring) {
            var locale = enchantment(world, "locale_magnification");
            var shield = enchantment(world, "media_shield");
            check(anvil(new ItemStack(Items.LEATHER_HELMET), locale, 1).isEmpty(),
                    "real anvil rejects the cloak enchantment on a vanilla helmet");
            cloak = anvil(new ItemStack(Mediaworks.CLOAK.get()), locale, 1);
            check(cloak.is(Mediaworks.CLOAK.get()), "real anvil accepts cloak-only enchantment");
            cloak = anvil(cloak, shield, 2);
            check(cloak.is(Mediaworks.CLOAK.get()), "real anvil adds the actual shield to a cloak");
            cloak = DyedItemColor.applyDyes(cloak, List.of(DyeColor.CYAN));
            player.setItemInHand(InteractionHand.OFF_HAND, cloak);
            cast(HexActions.WRITE.value(), new DoubleIota(736));
            world.setBlockAndUpdate(STORAGE, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) world.getBlockEntity(STORAGE)).setItem(0, cloak.copy());
            ((ChestBlockEntity) world.getBlockEntity(STORAGE)).setItem(1, new ItemStack(Items.AMETHYST_SHARD, 3));
        } else {
            cloak = ((ChestBlockEntity) world.getBlockEntity(STORAGE)).getItem(0).copy();
            check(cloak.is(Mediaworks.CLOAK.get())
                    && cloak.getEnchantmentLevel(enchantment(world, "locale_magnification")) == 1
                    && cloak.getEnchantmentLevel(enchantment(world, "media_shield")) == 2,
                    "native chest restored exact enchanted cloak");
        }
        tint = MagicCloak.tint(cloak);
        check(tint != (0xff000000 | MagicCloak.DEFAULT_COLOR), "real dye state stored on the cloak");
        player.setItemInHand(InteractionHand.OFF_HAND, cloak);
        var cloakSnapshot = cloak.copy();
        check(cloak.use(world, player, InteractionHand.OFF_HAND).consumesAction()
                && ItemStack.matches(player.getItemBySlot(EquipmentSlot.HEAD), cloakSnapshot),
                "native right-click equipment moves the cloak to the head slot");
    }

    private static Holder<Enchantment> enchantment(ServerLevel world, String name) {
        return world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Mediaworks.id(name)));
    }

    private ItemStack anvil(ItemStack target, Holder<Enchantment> enchantment, int level) {
        var menu = new AnvilMenu(70, player.getInventory());
        var book = new ItemStack(Items.ENCHANTED_BOOK);
        var contents = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        contents.set(enchantment, level);
        book.set(DataComponents.STORED_ENCHANTMENTS, contents.toImmutable());
        menu.getSlot(0).set(target);
        menu.getSlot(1).set(book);
        menu.createResult();
        return menu.getSlot(2).getItem().copy();
    }

    private long media() {
        return HexAPI.instance().findMediaHolder(player.getInventory().getItem(10)).withdrawMedia(-1, true);
    }

    private void verifyEquippedAndShield(ServerLevel world) {
        player.doTick();
        var cloak = player.getItemBySlot(EquipmentSlot.HEAD);
        check(MagicCloak.tint(cloak) == tint && Iota.tolerates(cast(action("cloak/read")), new DoubleIota(736)),
                "wearing the original cloak reads its native written iota and dye");
        var env = new StaffCastEnv(player, InteractionHand.MAIN_HAND);
        check(env.isVecInRange(player.position().add(39, 0, 0)) && !env.isVecInRange(player.position().add(41, 0, 0)),
                "equipped Locale Magnification adds the original eight blocks (radius " + env.getAmbitRadius() + ")");
        check(Iota.tolerates(cast(HexActions.GET_MEDIA.value()), new DoubleIota((double) FUND / MediaConstants.DUST_UNIT)),
                "registered available media reads actual staff inventory");
        check(Iota.tolerates(cast(action("get_pos_media"), new Vec3Iota(Vec3.atCenterOf(STORAGE))),
                new DoubleIota((3.0 * MediaConstants.SHARD_UNIT) / MediaConstants.DUST_UNIT)),
                "registered media query reads the actual chest's shard budget");
        var drop = new ItemEntity(world, player.getX(), player.getY(), player.getZ() + 3,
                new ItemStack(HexItems.CHARGED_AMETHYST.get()));
        check(world.addFreshEntity(drop) && Iota.tolerates(cast(action("get_entity_media"), new EntityIota(drop)),
                new DoubleIota((double) MediaConstants.CRYSTAL_UNIT / MediaConstants.DUST_UNIT)),
                "registered entity query reads an actual dropped crystal");

        shieldCost = (long) HexConfig.common().mediaToHealthRate();
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), shieldCost, shieldCost));
        float health = player.getHealth();
        var hurt = player.hurtServer(world, player.damageSources().cactus(), 5);
        check(hurt && Math.abs(player.getHealth() - (health - 4)) < 0.001f && media() == 0,
                "real Media Shield spends funded media and reduces blockable damage by 20 percent (hurt "
                        + hurt + ", health " + health + " -> " + player.getHealth() + ", media " + media() + ")");
    }

    private void verifyExhausted(ServerLevel world) {
        float health = player.getHealth();
        check(player.hurtServer(world, player.damageSources().cactus(), 5)
                && Math.abs(player.getHealth() - (health - 5)) < 0.001f && media() == 0,
                "unfunded cloak cannot absorb damage after exhaustion");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
    }

    private void complete(ServerLevel world) throws Exception {
        player.doTick();
        check(!new StaffCastEnv(player, InteractionHand.MAIN_HAND).isVecInRange(player.position().add(39, 0, 0))
                && cast(action("cloak/read")) instanceof NullIota, "removing the cloak removes both the ambit effect and the held iota");
        var dir = FMLPaths.GAMEDIR.get();
        if (!restoring) Files.writeString(dir.resolve("captured.txt"), "equipped real native cloak");
        LOG.info(restoring ? "MEDIAWORKS RESTART PASS" : "MEDIAWORKS CAPTURE PASS");
        Files.writeString(dir.resolve("acceptance-result.txt"), "PASS " + Files.readString(dir.resolve("expected-token.txt")));
        world.getServer().halt(false);
    }
}
