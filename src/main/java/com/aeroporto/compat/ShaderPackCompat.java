package com.aeroporto.compat;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Suporte a shaders: registra os blocos do mod nas listas de "luz de mod" dos shaderpacks no padrão
 * Complementary / Euphoria Patches (pastas extraídas em shaderpacks/). Assim as luzes ganham luz colorida e
 * brilho calculado pelos pixels claros da textura (o flash das luzes animadas brilha, o quadro apagado não).
 *
 * Roda ao abrir o jogo e é idempotente: remove entradas antigas do mod e recoloca as atuais, então funciona
 * também nas pastas novas que o Euphoria Patcher cria a cada atualização. Shaderpacks em .zip não são tocados.
 * Antes da primeira alteração guarda uma cópia em block.properties.aeroporto-backup.
 */
public final class ShaderPackCompat {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = "aeroporto:";

    /** ID do shader -> blocos/estados. IDs da seção 1.13+ do block.properties do Euphoria Patches. */
    private static final Map<String, String> ENTRIES = new LinkedHashMap<>();

    static {
        StringBuilder yellowSigns = new StringBuilder();
        for (int i = 0; i <= 12; i++) yellowSigns.append(NS).append("taxiway_sign:symbol=").append(i).append(' ');
        // Luzes brancas
        // Luzes que apagam com clique entram só acesas (LIT): apagadas não brilham no shader.
        ENTRIES.put("21000", lit("edge_light_white") + NS + "approach_light " + lit("rotating_beacon") + lit("hangar_lamp")
                + lit("heliport_beacon") + lit("obstruction_light_white")
                // o Euphoria usa a fonte branca também para preto e cinza
                + lit("obstruction_light_light_gray") + lit("obstruction_light_gray") + lit("obstruction_light_black").trim());
        ENTRIES.put("21002", lit("obstruction_light_brown").trim());
        // Vermelhas (inclui a placa PARE)
        ENTRIES.put("21004", lit("edge_light_red") + lit("obstruction_light") + NS + "taxiway_sign:symbol=13");
        // Amarelas (placas de posição e direção)
        ENTRIES.put("21006", lit("obstruction_light_orange").trim());
        ENTRIES.put("21008", lit("edge_light_yellow") + lit("obstruction_light_yellow") + yellowSigns.toString().trim());
        ENTRIES.put("21010", lit("obstruction_light_lime").trim());
        ENTRIES.put("21012", lit("edge_light_green") + lit("obstruction_light_green").trim());
        ENTRIES.put("21014", lit("obstruction_light_cyan").trim());
        ENTRIES.put("21016", lit("obstruction_light_light_blue").trim());
        ENTRIES.put("21018", lit("edge_light_blue") + lit("obstruction_light_blue").trim());
        ENTRIES.put("21020", lit("obstruction_light_purple").trim());
        ENTRIES.put("21022", lit("obstruction_light_magenta").trim());
        ENTRIES.put("21024", lit("obstruction_light_pink").trim());
    }

    private static String lit(String block) {
        return NS + block + ":lit=true ";
    }

    private static final Pattern OLD_TOKENS = Pattern.compile(Pattern.quote(NS) + "[^\\s\\\\]+[ \\t]?");

    private ShaderPackCompat() {}

    public static void run() {
        Path dir = FMLPaths.GAMEDIR.get().resolve("shaderpacks");
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> packs = Files.list(dir)) {
            packs.filter(Files::isDirectory)
                    .map(p -> p.resolve("shaders").resolve("block.properties"))
                    .filter(Files::isRegularFile)
                    .forEach(ShaderPackCompat::patch);
        } catch (IOException e) {
            LOG.warn("[Aeroporto] Não foi possível listar shaderpacks: {}", e.toString());
        }
    }

    private static void patch(Path file) {
        try {
            // ISO-8859-1 preserva os bytes do arquivo exatamente (as entradas do mod são ASCII).
            String original = Files.readString(file, StandardCharsets.ISO_8859_1);
            if (!original.contains("Modded Light Source")) return; // não é um pack no padrão Euphoria
            String text = OLD_TOKENS.matcher(original).replaceAll("");
            int section = text.indexOf("#if MC_VERSION >= 11300");
            if (section < 0) return;
            for (Map.Entry<String, String> e : ENTRIES.entrySet()) {
                Matcher m = Pattern.compile("(?m)^block\\." + e.getKey() + "[ \\t]*=[ \\t]*").matcher(text);
                if (!m.find(section)) {
                    LOG.warn("[Aeroporto] {}: block.{} não encontrado, pulando.", file, e.getKey());
                    continue;
                }
                text = text.substring(0, m.end()) + e.getValue() + " " + text.substring(m.end());
            }
            if (text.equals(original)) return;

            Path backup = file.resolveSibling("block.properties.aeroporto-backup");
            if (!Files.exists(backup)) Files.writeString(backup, original, StandardCharsets.ISO_8859_1);
            Files.writeString(file, text, StandardCharsets.ISO_8859_1);
            LOG.info("[Aeroporto] Suporte a shader aplicado em {}", file.getParent().getParent().getFileName());
        } catch (IOException | RuntimeException e) {
            LOG.warn("[Aeroporto] Falha ao aplicar suporte a shader em {}: {}", file, e.toString());
        }
    }
}
