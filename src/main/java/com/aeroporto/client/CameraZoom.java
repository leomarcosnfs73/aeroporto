package com.aeroporto.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * Afasta a câmera de terceira pessoa (o vanilla fixa 4 blocos, e a cauda das aeronaves tapava a visão).
 * O Forge 1.20.1 não tem evento para a distância, então chamamos os métodos da própria Camera por reflexão
 * (nome SRG no jogo instalado, nome oficial no ambiente de desenvolvimento). Se falhar, fica a distância normal.
 */
final class CameraZoom {
    private static final Logger LOG = LogUtils.getLogger();
    private static Method setPosition, move, getMaxZoom, setRotation;
    private static boolean broken;

    private CameraZoom() {}

    private static Method find(String srg, String official, Class<?>... args) throws NoSuchMethodException {
        try {
            return Camera.class.getDeclaredMethod(srg, args);
        } catch (NoSuchMethodException e) {
            return Camera.class.getDeclaredMethod(official, args);
        }
    }

    /** {@code yaw} NaN = mantém a direção do vanilla; um valor = vira a câmera para lá antes de afastar (olhar para trás). */
    static void apply(Camera camera, Entity viewer, float partialTick, double distance, float yaw, float pitch) {
        if (broken) return;
        try {
            if (move == null) {
                setPosition = find("m_90581_", "setPosition", Vec3.class);
                move = find("m_90568_", "move", double.class, double.class, double.class);
                getMaxZoom = find("m_90566_", "getMaxZoom", double.class);
                setRotation = find("m_90572_", "setRotation", float.class, float.class);
                setRotation.setAccessible(true);
                setPosition.setAccessible(true);
                move.setAccessible(true);
                getMaxZoom.setAccessible(true);
            }
            if (!Float.isNaN(yaw)) setRotation.invoke(camera, yaw, pitch);
            setPosition.invoke(camera, viewer.getEyePosition(partialTick));
            double zoom = (double) getMaxZoom.invoke(camera, distance); // respeita paredes, como o vanilla
            move.invoke(camera, -zoom, 0D, 0D);
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            LOG.warn("[Aeroporto] Não deu para afastar a câmera das aeronaves: {}", e.toString());
        }
    }
}
