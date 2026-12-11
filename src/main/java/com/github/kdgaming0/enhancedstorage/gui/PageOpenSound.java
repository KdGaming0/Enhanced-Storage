package com.github.kdgaming0.enhancedstorage.gui;

import com.github.kdgaming0.enhancedstorage.config.EnhancedStorageConfig;
import com.github.kdgaming0.enhancedstorage.storage.data.StorageKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;

/**
 * Page Open Sound: when a page is clicked in the overlay, plays the open sound right away and drops the server's copy
 * when it arrives. Only page switches started from the overlay are affected.
 */
public final class PageOpenSound {

    private record Sound(Identifier id, SoundSource source, float volume, float minPitch, float maxPitch) { }

    private static final Sound ENDER_CHEST = new Sound(
            SoundEvents.ENDER_CHEST_OPEN.location(), SoundSource.BLOCKS, 0.5f, 0.40f, 0.86f);
    private static final Sound BACKPACK = new Sound(
            SoundEvents.HORSE_ARMOR.value().location(), SoundSource.NEUTRAL, 0.5f, 0.0f, 0.57f);
    private static final Set<Identifier> SERVER_SOUNDS = Set.of(ENDER_CHEST.id(), BACKPACK.id());

    private static final long WINDOW_MS = 2500;
    private record Request(StorageKey key, long until) { }
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Deque<Request> awaiting = new ArrayDeque<>();

    private PageOpenSound() {
    }

    public static void onPageOpenRequested(StorageKey key) {
        if (!EnhancedStorageConfig.instantOpenSound) return;
        Sound sound = soundFor(key.type());
        if (sound == null) return;
        long now = Util.getMillis();
        expire(now);
        for (Request request : awaiting) {
            if (request.key().equals(key)) return;
        }
        awaiting.addLast(new Request(key, now + WINDOW_MS));
        float pitch = sound.minPitch() + RANDOM.nextFloat() * (sound.maxPitch() - sound.minPitch());
        float volume = sound.volume() * EnhancedStorageConfig.openSoundVolume / 100f;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound.id(), sound.source(),
                volume, pitch, RANDOM, false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    private static @Nullable Sound soundFor(StorageKey.Type type) {
        Sound hypixel = switch (type) {
            case ENDER_CHEST, RIFT -> ENDER_CHEST;
            case BACKPACK -> BACKPACK;
            case STORAGE_INDEX -> null;
        };
        if (hypixel == null) return null;
        return switch (EnhancedStorageConfig.openSound) {
            case HYPIXEL -> hypixel;
            case ENDER_CHEST -> ENDER_CHEST;
            case BACKPACK -> BACKPACK;
            case CUSTOM -> {
                Sound custom = customSound();
                yield custom != null ? custom : hypixel;
            }
        };
    }

    private static @Nullable Sound customSound() {
        Identifier id = soundId(EnhancedStorageConfig.customOpenSound);
        if (id == null) return null;
        return new Sound(id, SoundSource.UI, 0.5f, 1f, 1f);
    }

    public static boolean isSoundName(String name) {
        return soundId(name) != null;
    }

    private static @Nullable Identifier soundId(String name) {
        Identifier id = Identifier.tryParse(name.trim());
        if (id == null || Minecraft.getInstance().getSoundManager().getSoundEvent(id) == null) return null;
        return id;
    }

    public static boolean shouldSuppress(ClientboundSoundPacket packet) {
        if (awaiting.isEmpty()) return false;
        expire(Util.getMillis());
        if (awaiting.isEmpty()) return false;
        if (!SERVER_SOUNDS.contains(packet.getSound().value().location())) return false;
        awaiting.removeFirst();
        return true;
    }

    public static void onStorageClosed() {
        awaiting.clear();
    }

    private static void expire(long now) {
        while (!awaiting.isEmpty() && now > awaiting.peekFirst().until()) awaiting.removeFirst();
    }
}
