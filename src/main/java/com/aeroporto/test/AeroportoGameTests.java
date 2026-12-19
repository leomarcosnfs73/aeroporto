package com.aeroporto.test;

import com.aeroporto.Aeroporto;
import com.aeroporto.aircraft.AircraftEntity;
import com.aeroporto.aircraft.PlaneEntity;
import com.aeroporto.block.FuelPumpBlock;
import com.aeroporto.block.HangarDoorBlock;
import com.aeroporto.block.entity.FuelPumpBlockEntity;
import com.aeroporto.door.HangarDoorScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Testes automáticos (rodam só com {@code gradlew runGameTestServer}; no jogo normal ficam desligados).
 */
@GameTestHolder(Aeroporto.MODID)
@PrefixGameTestTemplate(false)
public class AeroportoGameTests {
    private static final int W = 3, H = 3, Z = 3;

    private static void buildDoor(GameTestHelper h) {
        BlockState base = Aeroporto.HANGAR_DOOR.get().defaultBlockState().setValue(HangarDoorBlock.AXIS, Direction.Axis.X);
        for (int x = 1; x <= W; x++) for (int y = 1; y <= H; y++) h.setBlock(new BlockPos(x, y, Z), base);
        for (int x = 1; x <= W; x++)
            for (int y = 1; y <= H; y++) {
                BlockPos abs = h.absolutePos(new BlockPos(x, y, Z));
                h.getLevel().setBlock(abs, Block.updateFromNeighbourShapes(h.getLevel().getBlockState(abs), h.getLevel(), abs), 2);
            }
    }

    private static boolean doorIs(GameTestHelper h, boolean open) {
        for (int x = 1; x <= W; x++)
            for (int y = 1; y <= H; y++) {
                BlockState s = h.getBlockState(new BlockPos(x, y, Z));
                if (!(s.getBlock() instanceof HangarDoorBlock) || s.getValue(HangarDoorBlock.OPEN) != open) return false;
            }
        return true;
    }

    private static void checkFlags(GameTestHelper h) {
        BlockState top = h.getBlockState(new BlockPos(2, H, Z));
        BlockState bottom = h.getBlockState(new BlockPos(2, 1, Z));
        BlockState middle = h.getBlockState(new BlockPos(2, 2, Z));
        if (!top.getValue(HangarDoorBlock.TOP) || top.getValue(HangarDoorBlock.BOTTOM)) h.fail("topo com TOP/BOTTOM errados");
        if (!bottom.getValue(HangarDoorBlock.BOTTOM) || bottom.getValue(HangarDoorBlock.TOP)) h.fail("base com TOP/BOTTOM errados");
        if (middle.getValue(HangarDoorBlock.TOP) || middle.getValue(HangarDoorBlock.BOTTOM)) h.fail("meio com TOP/BOTTOM errados");
    }

    @GameTest(template = "empty8", timeoutTicks = 200)
    public static void hangarDoorClick(GameTestHelper h) {
        buildDoor(h);
        checkFlags(h);
        BlockPos clicked = h.absolutePos(new BlockPos(2, 2, Z));
        h.startSequence()
                .thenExecute(() -> HangarDoorScheduler.start(h.getLevel(), clicked, true))
                .thenWaitUntil(() -> { if (!doorIs(h, true)) h.fail("portão não abriu"); })
                .thenExecute(() -> {
                    BlockPos mid = new BlockPos(2, 2, Z);
                    if (!h.getBlockState(mid).getCollisionShape(h.getLevel(), h.absolutePos(mid), CollisionContext.empty()).isEmpty())
                        h.fail("painel aberto ainda tem colisão");
                    BlockPos top = new BlockPos(2, H, Z);
                    if (h.getBlockState(top).getCollisionShape(h.getLevel(), h.absolutePos(top), CollisionContext.empty()).isEmpty())
                        h.fail("rolo do topo sem colisão");
                    HangarDoorScheduler.start(h.getLevel(), clicked, false);
                })
                .thenWaitUntil(() -> { if (!doorIs(h, false)) h.fail("portão não fechou"); })
                .thenSucceed();
    }

    @GameTest(template = "empty8", timeoutTicks = 200)
    public static void hangarDoorRedstone(GameTestHelper h) {
        buildDoor(h);
        BlockPos lever = new BlockPos(W + 1, 1, Z);
        h.startSequence()
                .thenExecute(() -> h.setBlock(lever, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> { if (!doorIs(h, true)) h.fail("redstone não abriu"); })
                .thenExecute(() -> h.setBlock(lever, Blocks.AIR))
                .thenWaitUntil(() -> { if (!doorIs(h, false)) h.fail("tirar redstone não fechou"); })
                .thenSucceed();
    }

    @GameTest(template = "empty8")
    public static void fuelPumpStorage(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, Aeroporto.FUEL_PUMP.get());
        if (!(h.getBlockEntity(pos) instanceof FuelPumpBlockEntity pump)) {
            h.fail("bomba sem block entity");
            return;
        }
        if (!pump.canPlaceItem(0, new ItemStack(Items.COAL))) h.fail("carvão recusado");
        if (pump.canPlaceItem(0, new ItemStack(Items.DIRT))) h.fail("terra aceita como combustível");
        pump.setItem(0, new ItemStack(Items.COAL, 64));
        int fill = h.getBlockState(pos).getValue(FuelPumpBlock.FILL);
        if (fill != 1) h.fail("nível esperado 1, veio " + fill);
        for (int i = 1; i < FuelPumpBlockEntity.SIZE; i++) pump.setItem(i, new ItemStack(Items.COAL, 64));
        fill = h.getBlockState(pos).getValue(FuelPumpBlock.FILL);
        if (fill != 4) h.fail("nível cheio esperado 4, veio " + fill);
        h.succeed();
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /** Sem piloto, cada aeronave cai e pousa no chão inteira (queda curta não é batida). */
    private static void fallsAndLands(GameTestHelper h, EntityType<? extends AircraftEntity> type) {
        floor(h);
        AircraftEntity aircraft = h.spawn(type, new BlockPos(4, 4, 4));
        float full = aircraft.spec().maxHealth();
        h.startSequence()
                .thenWaitUntil(() -> { if (!aircraft.onGround()) h.fail("ainda não pousou"); })
                .thenIdle(10)
                .thenExecute(() -> {
                    if (!aircraft.isAlive()) h.fail("aeronave sumiu");
                    if (aircraft.getHealth() < full) h.fail("tomou dano no pouso: " + aircraft.getHealth());
                    double y = aircraft.getY() - h.absolutePos(BlockPos.ZERO).getY();
                    if (Math.abs(y - 1) > 0.05) h.fail("parou na altura errada: " + y);
                    if (aircraft.getDeltaMovement().horizontalDistance() > 0.01) h.fail("deslizando sozinha");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty8", timeoutTicks = 120)
    public static void planeFallsAndLands(GameTestHelper h) {
        fallsAndLands(h, Aeroporto.PLANE.get());
    }

    @GameTest(template = "empty8", timeoutTicks = 120)
    public static void helicopterFallsAndLands(GameTestHelper h) {
        fallsAndLands(h, Aeroporto.HELICOPTER.get());
    }

    @GameTest(template = "empty8", timeoutTicks = 120)
    public static void droneFallsAndLands(GameTestHelper h) {
        fallsAndLands(h, Aeroporto.DRONE.get());
    }

    /** A bomba abastece as aeronaves do mod; balde de lava devolve o balde vazio. */
    @GameTest(template = "empty8", timeoutTicks = 120)
    public static void pumpRefuelsPlane(GameTestHelper h) {
        floor(h);
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, Aeroporto.FUEL_PUMP.get());
        FuelPumpBlockEntity pump = (FuelPumpBlockEntity) h.getBlockEntity(pos);
        pump.setItem(0, new ItemStack(Items.LAVA_BUCKET));
        pump.setItem(1, new ItemStack(Items.COAL, 8));
        PlaneEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(5, 1, 5));
        int expected = 20000 + 8 * 1600;
        h.startSequence()
                .thenWaitUntil(() -> { if (plane.getFuel() < expected) h.fail("combustível " + plane.getFuel()); })
                .thenExecute(() -> {
                    if (plane.getFuel() != expected) h.fail("combustível esperado " + expected + ", veio " + plane.getFuel());
                    if (!pump.getItem(0).is(Items.BUCKET)) h.fail("balde não voltou: " + pump.getItem(0));
                    if (!pump.getItem(1).isEmpty()) h.fail("sobrou carvão: " + pump.getItem(1));
                })
                .thenSucceed();
    }

    /** Jogador desmonta a aeronave em poucos golpes e recebe o item de volta. */
    @GameTest(template = "empty8")
    public static void playerBreaksPlane(GameTestHelper h) {
        floor(h);
        PlaneEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 1, 4));
        Player player = h.makeMockPlayer();
        player.getAbilities().instabuild = false;
        int hits = 0;
        while (plane.isAlive() && hits < 20) {
            plane.hurt(h.getLevel().damageSources().playerAttack(player), 1F);
            hits++;
        }
        if (plane.isAlive()) h.fail("não quebrou em 20 golpes");
        if (hits > 8) h.fail("golpes demais: " + hits);
        boolean dropped = !h.getLevel().getEntitiesOfClass(ItemEntity.class, plane.getBoundingBox().inflate(3),
                e -> e.getItem().is(Aeroporto.PLANE_ITEM.get())).isEmpty();
        if (!dropped) h.fail("item do avião não caiu");
        boolean samePaint = !h.getLevel().getEntitiesOfClass(ItemEntity.class, plane.getBoundingBox().inflate(3),
                e -> e.getItem().getTag() != null && e.getItem().getTag().getInt("Palette") == plane.getPalette()).isEmpty();
        if (!samePaint) h.fail("o item não guardou a pintura " + plane.getPalette());
        h.succeed();
    }

    /** Aviso de estol: não dispara numa aproximação normal de pouso; em voo olha o ângulo de ataque e a velocidade. */
    @GameTest(template = "empty8")
    public static void stallWarningIgnoresNormalLanding(GameTestHelper h) {
        floor(h);
        PlaneEntity plane = (PlaneEntity) h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 1, 4));
        plane.setNoGravity(true);
        // (altura, km/h, nariz acima do horizonte, ângulo da trajetória, trem baixado) -> deve avisar?
        record Case(double height, double kmh, float nose, float path, boolean gear, boolean warn, String what) {}
        List<Case> cases = List.of(
                new Case(2.5, 55, 0, -3, true, false, "aproximação normal a 55 km/h"),
                new Case(2.5, 34, 0, -3, true, true, "pousando devagar demais (34 km/h)"),
                new Case(2.5, 75, 0, 0, false, false, "voo nivelado a 75 km/h"),
                new Case(2.5, 50, 0, 0, false, true, "voo a 50 km/h (devagar)"),
                new Case(2.5, 75, 20, 20, false, false, "subida de 20° a 75 km/h, trajetória acompanhando o nariz"),
                new Case(2.5, 75, 20, 2, false, true, "nariz 20° acima mas avião afundando (ângulo de ataque alto)"));
        for (Case c : cases) {
            Vec3 p = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 4))).add(0, c.height(), 0);
            plane.setPos(p.x, p.y, p.z);
            plane.applyControl(0F, 0.5F, c.gear());
            plane.setXRot(-c.nose());
            plane.setDeltaMovement(Vec3.directionFromRotation(-c.path(), plane.getYRot()).scale(c.kmh() / 72.0));
            if (plane.isStalling() != c.warn()) h.fail((c.warn() ? "faltou aviso: " : "aviso indevido: ") + c.what());
        }
        h.succeed();
    }

    /**
     * O makeMockPlayer do vanilla finge ser o jogador local (o servidor simularia o voo); este piloto é "remoto", como
     * um jogador de verdade, cujo jogo é quem simula e manda o estado.
     */
    private static Player remotePilot(GameTestHelper h) {
        return new Player(h.getLevel(), h.absolutePos(new BlockPos(4, 1, 4)), 0F,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "piloto-teste")) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
        };
    }

    /**
     * Servidor atrasado ("Can't keep up!"): ao recuperar, aplica de uma vez os movimentos que o piloto mandou e o avião
     * "pula" dezenas de blocos num tick. Não pode contar como batida (antes destruía o avião no ar).
     */
    @GameTest(template = "empty8")
    public static void serverLagJumpIsNotACrash(GameTestHelper h) {
        floor(h);
        AircraftEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 3, 4));
        Player pilot = remotePilot(h);
        float full = plane.getHealth();
        h.startSequence()
                .thenExecute(() -> {
                    if (!pilot.startRiding(plane, true)) h.fail("piloto não embarcou");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    plane.setPos(plane.getX() + 40, plane.getY(), plane.getZ());   // 40 blocos num tick
                    plane.horizontalCollision = true;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    plane.setPos(plane.getX() - 40, plane.getY(), plane.getZ());
                    plane.horizontalCollision = true;
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    if (plane.isRemoved()) h.fail("avião destruído pelo pulo de atraso do servidor");
                    if (plane.getHealth() < full) h.fail("avião levou dano do pulo: " + plane.getHealth() + "/" + full);
                })
                .thenSucceed();
    }

    /** Indo para terreno que ainda não carregou, a aeronave espera parada em vez de entrar no vazio. */
    @GameTest(template = "empty8")
    public static void aircraftWaitsForUnloadedTerrain(GameTestHelper h) {
        floor(h);
        AircraftEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 3, 4));
        plane.setNoGravity(true);
        Vec3 start = plane.position();
        plane.setDeltaMovement(800, 0, 0);          // daqui a 8 ticks estaria a milhares de blocos: chunk não carregado
        h.runAfterDelay(3, () -> {
            if (!plane.isWaitingForTerrain()) h.fail("não esperou o terreno carregar");
            if (plane.position().distanceTo(start) > 0.01) h.fail("andou para o terreno não carregado");
            plane.setDeltaMovement(0, 0, 0);
            h.runAfterDelay(1, () -> {
                // ainda segura a velocidade que tinha até o terreno chegar
                if (!plane.isWaitingForTerrain()) h.fail("soltou antes do terreno carregar");
                h.succeed();
            });
        });
    }

    /** Desmontar com golpes não gasta a estrutura; o item guarda dano e combustível e a aeronave volta igual. */
    @GameTest(template = "empty8")
    public static void dismantledItemKeepsCondition(GameTestHelper h) {
        floor(h);
        AircraftEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 1, 4));
        Player player = remotePilot(h);
        h.runAfterDelay(1, () -> {
            plane.hurt(h.getLevel().damageSources().generic(), 33F);      // dano de verdade: 60 -> 27
            plane.setFuel(5000);
            float health = plane.getHealth();
            if (health > 28F || health < 26F) h.fail("dano não aplicado: " + health);
            for (int i = 0; i < 7 && !plane.isRemoved(); i++) {
                plane.hurt(h.getLevel().damageSources().playerAttack(player), 1F);
                if (!plane.isRemoved() && plane.getHealth() != health) h.fail("golpe gastou a estrutura");
            }
            if (!plane.isRemoved()) plane.hurt(h.getLevel().damageSources().playerAttack(player), 1F);
            if (!plane.isRemoved()) h.fail("8 socos não desmontaram o avião");
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, plane.getBoundingBox().inflate(3));
            ItemEntity drop = drops.stream().filter(e -> e.getItem().is(Aeroporto.PLANE_ITEM.get())).findFirst().orElse(null);
            if (drop == null) { h.fail("não virou item"); return; }
            CompoundTag tag = drop.getItem().getTag();
            if (tag == null || Math.abs(tag.getFloat("Health") - health) > 0.01F || tag.getInt("Fuel") != 5000) {
                h.fail("item não guardou o estado: " + tag);
            }
            AircraftEntity again = h.spawn(Aeroporto.PLANE.get(), new BlockPos(2, 1, 2));
            again.loadFromItem(tag);
            if (Math.abs(again.getHealth() - health) > 0.01F || again.getFuel() != 5000) h.fail("não voltou no mesmo estado");
            h.succeed();
        });
    }

    /** Servidor com allow-flight=false expulsa quem voa em veículo "com gravidade": aeronave nunca pode ter. */
    @GameTest(template = "empty8")
    public static void aircraftNeverCountsAsFloatingVehicle(GameTestHelper h) {
        AircraftEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 3, 4));
        CompoundTag tag = new CompoundTag();
        plane.saveWithoutId(tag);
        tag.putBoolean("NoGravity", false);                    // como um /summon com NBT ou /data faria
        plane.load(tag);
        if (!plane.isNoGravity()) h.fail("aeronave ficou com gravidade vanilla: servidor expulsaria o piloto");
        h.succeed();
    }

    /** Faixas do velocímetro e alarme de overspeed: amarelo acima de 150, alarme acima de 180, desliga abaixo de 175. */
    @GameTest(template = "empty8")
    public static void overspeedBands(GameTestHelper h) {
        if (PlaneEntity.speedBand(141) != 0 || PlaneEntity.speedBand(160) != 1 || PlaneEntity.speedBand(197) != 2) {
            h.fail("faixas de velocidade erradas");
        }
        AircraftEntity e = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 3, 4));
        PlaneEntity plane = (PlaneEntity) e;
        java.util.function.DoubleFunction<Boolean> at = kmh -> {
            plane.setDeltaMovement(new Vec3(0, 0, kmh / 72.0));          // blocos/tick = km/h / 72
            return plane.isOverspeed();
        };
        if (at.apply(170)) h.fail("alarme abaixo da VNE");
        if (!at.apply(190)) h.fail("sem alarme acima da VNE");
        if (!at.apply(177)) h.fail("alarme desligou antes de cair abaixo de 175");
        if (at.apply(170)) h.fail("alarme não desligou abaixo de 175");
        h.succeed();
    }

    /** Avião no chão: S com potência zero freia, para e depois anda de ré devagar; soltando, para. */
    @GameTest(template = "empty8", timeoutTicks = 200)
    public static void planeReversesOnGround(GameTestHelper h) {
        floor(h);
        AircraftEntity e = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 1, 4));
        PlaneEntity plane = (PlaneEntity) e;
        com.aeroporto.aircraft.AircraftInput back = new com.aeroporto.aircraft.AircraftInput(false, true, false, false, false, false, false, false);
        h.runAfterDelay(5, () -> {
            Vec3 start = plane.position();
            Vec3 nose = Vec3.directionFromRotation(0, plane.getYRot());
            for (int i = 0; i < 40; i++) {
                plane.simulateTick(back, true);
            }
            Vec3 moved = plane.position().subtract(start);
            double along = moved.x * nose.x + moved.z * nose.z;
            if (along > -0.5) h.fail("não andou de ré: " + along + " chão=" + plane.onGround() + " trem=" + plane.isGearDown() + " vel=" + plane.getDeltaMovement() + " colH=" + plane.horizontalCollision);
            double kmh = plane.getDeltaMovement().horizontalDistance() * 72;
            if (kmh > 7.5) h.fail("ré rápida demais: " + kmh + " km/h");
            for (int i = 0; i < 40; i++) plane.simulateTick(com.aeroporto.aircraft.AircraftInput.NONE, true);
            if (plane.getDeltaMovement().horizontalDistance() > 0.01) h.fail("não parou ao soltar o S");
            h.succeed();
        });
    }

    /** Toda aeronave nova sai com uma pintura válida. */
    @GameTest(template = "empty8")
    public static void aircraftGetsPalette(GameTestHelper h) {
        floor(h);
        AircraftEntity heli = h.spawn(Aeroporto.HELICOPTER.get(), new BlockPos(4, 1, 4));
        h.runAfterDelay(2, () -> {
            int p = heli.getPalette();
            if (p < 0 || p >= heli.paletteCount()) h.fail("pintura fora da faixa: " + p);
            h.succeed();
        });
    }

    /** Piloto desce com o rotor a toda: as pás continuam girando e param devagar (não de uma vez). */
    @GameTest(template = "empty8", timeoutTicks = 700)
    public static void helicopterRotorWindsDown(GameTestHelper h) {
        floor(h);
        AircraftEntity heli = h.spawn(Aeroporto.HELICOPTER.get(), new BlockPos(4, 1, 4));
        Player pilot = remotePilot(h);
        h.startSequence()
                .thenExecute(() -> {
                    if (!pilot.startRiding(heli, true)) h.fail("piloto não embarcou");
                    heli.applyControl(0F, 1F, true);            // como se o jogo do piloto mandasse rotor a 100%
                })
                .thenIdle(3)
                .thenExecute(pilot::stopRiding)
                .thenIdle(40)
                .thenExecute(() -> {
                    float rpm = heli.getThrottle();
                    if (rpm < 0.6F) h.fail("rotor parou rápido demais: " + rpm + " depois de 2 s");
                })
                .thenWaitUntil(() -> { if (heli.getThrottle() > 0.02F) h.fail("rotor ainda girando: " + heli.getThrottle()); })
                .thenSucceed();
    }
}
