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

    /** Reservatório: galão cheio despeja, galão vazio sai cheio; nível do visor acompanha o tanque. */
    @GameTest(template = "empty8")
    public static void fuelPumpStorage(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, Aeroporto.FUEL_PUMP.get());
        FuelPumpBlockEntity pump = (FuelPumpBlockEntity) h.getBlockEntity(pos);
        if (pump.canPlaceItem(0, new ItemStack(Items.COAL))) h.fail("carvão aceito na bomba");
        if (!pump.canPlaceItem(0, new ItemStack(Aeroporto.JERRYCAN.get()))) h.fail("galão vazio recusado");
        pump.setItem(FuelPumpBlockEntity.IN, new ItemStack(Aeroporto.AVGAS.get(), 3));
        h.startSequence()
                .thenWaitUntil(() -> { if (pump.tankMl() < 60_000) h.fail("despejou " + pump.tankMl()); })
                .thenExecute(() -> {
                    if (pump.getItem(FuelPumpBlockEntity.OUT).getCount() != 3) h.fail("galões vazios: " + pump.getItem(FuelPumpBlockEntity.OUT));
                    if (h.getBlockState(pos).getValue(FuelPumpBlock.FILL) != 1) h.fail("nível do visor");
                    pump.setItem(FuelPumpBlockEntity.OUT, ItemStack.EMPTY);
                    pump.setItem(FuelPumpBlockEntity.IN, new ItemStack(Aeroporto.JERRYCAN.get(), 2));
                })
                .thenWaitUntil(() -> { if (pump.getItem(FuelPumpBlockEntity.OUT).getCount() < 2) h.fail("enchendo"); })
                .thenExecute(() -> {
                    if (!pump.getItem(FuelPumpBlockEntity.OUT).is(Aeroporto.AVGAS.get())) h.fail("não saiu AVGAS");
                    if (pump.tankMl() != 20_000) h.fail("tanque " + pump.tankMl());
                    pump.fill(FuelPumpBlockEntity.CAPACITY_ML);
                    if (h.getBlockState(pos).getValue(FuelPumpBlock.FILL) != 4) h.fail("cheia sem nível 4");
                })
                .thenSucceed();
    }

    /** Destilador Acoplado: o AVGAS vai direto para a bomba encostada. */
    @GameTest(template = "empty8", timeoutTicks = 600)
    public static void pumpDistillerFillsPump(GameTestHelper h) {
        BlockPos pumpPos = new BlockPos(2, 1, 2), dPos = new BlockPos(3, 1, 2);
        h.setBlock(pumpPos, Aeroporto.FUEL_PUMP.get());
        h.setBlock(dPos, Aeroporto.PUMP_DISTILLER.get());
        FuelPumpBlockEntity pump = (FuelPumpBlockEntity) h.getBlockEntity(pumpPos);
        var d = (com.aeroporto.block.entity.DistillerBlockEntity) h.getBlockEntity(dPos);
        d.setItem(0, new ItemStack(Items.COAL_BLOCK, 2));
        h.succeedWhen(() -> {
            if (pump.tankMl() != 80_000) h.fail("bomba com " + pump.tankMl());
            if (d.tankMl() != 0) h.fail("ficou no destilador " + d.tankMl());
        });
    }

    /** Luz colocada na parede encosta no bloco de apoio; luminária de hangar nasce no teto e pode ir para o chão. */
    @GameTest(template = "empty8")
    public static void lightsAttachToWalls(GameTestHelper h) {
        var F = com.aeroporto.block.LightBlock.FACING;
        var obs = Aeroporto.OBSTRUCTION_LIGHT.get().defaultBlockState();
        if (obs.getValue(F) != net.minecraft.core.Direction.UP) h.fail("luz de obstáculo não nasce no chão");
        var box = obs.setValue(F, net.minecraft.core.Direction.NORTH).getShape(h.getLevel(), BlockPos.ZERO).bounds();
        if (box.maxZ < 0.999) h.fail("na parede norte não encosta no bloco ao sul: " + box);
        box = obs.setValue(F, net.minecraft.core.Direction.EAST).getShape(h.getLevel(), BlockPos.ZERO).bounds();
        if (box.minX > 0.001) h.fail("na parede leste não encosta no bloco a oeste: " + box);
        box = obs.setValue(F, net.minecraft.core.Direction.DOWN).getShape(h.getLevel(), BlockPos.ZERO).bounds();
        if (box.maxY < 0.999) h.fail("no teto não encosta em cima: " + box);
        var lamp = Aeroporto.HANGAR_LAMP.get().defaultBlockState();
        if (lamp.getValue(F) != net.minecraft.core.Direction.DOWN) h.fail("luminária não nasce no teto");
        if (lamp.getShape(h.getLevel(), BlockPos.ZERO).bounds().maxY < 0.999) h.fail("luminária solta do teto");
        if (lamp.setValue(F, net.minecraft.core.Direction.UP).getShape(h.getLevel(), BlockPos.ZERO).bounds().minY > 0.001) h.fail("luminária no chão flutuando");
        h.succeed();
    }

    /** As 10 cores extras da luz de obstáculo existem, saem acesas (nível 7) e apagam. */
    @GameTest(template = "empty8")
    public static void obstructionLightColors(GameTestHelper h) {
        for (String c : Aeroporto.OBSTRUCTION_COLORS) {
            var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                    new net.minecraft.resources.ResourceLocation(Aeroporto.MODID, "obstruction_light_" + c));
            if (!(block instanceof com.aeroporto.block.LightBlock)) {
                h.fail("falta obstruction_light_" + c);
                return;
            }
            var on = block.defaultBlockState();
            if (on.getLightEmission() != 7) h.fail(c + " não ilumina 7");
            if (on.setValue(com.aeroporto.block.LightBlock.LIT, false).getLightEmission() != 0) h.fail(c + " não apaga");
        }
        h.succeed();
    }

    /** Aeronave estacionada: zumbi, explosão, fogo e lava não causam dano; nem uma batida a destrói sem ninguém dentro. */
    @GameTest(template = "empty8")
    public static void parkedAircraftSurvives(GameTestHelper h) {
        floor(h);
        PlaneEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 1, 4));
        var zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        float full = plane.getHealth();
        var src = h.getLevel().damageSources();
        plane.hurt(src.mobAttack(zombie), 500);
        plane.hurt(src.explosion(null, null), 500);
        plane.hurt(src.onFire(), 500);
        plane.hurt(src.lava(), 500);
        if (plane.getHealth() != full) h.fail("estacionada levou dano: " + plane.getHealth());
        plane.crash(9999);
        if (!plane.isAlive() || plane.getHealth() < 1) h.fail("batida sem ninguém dentro destruiu");
        h.succeed();
    }

    /**
     * Pular do monomotor no ar abre o paraquedas (não dá para soltar no ar); o avião largado cai e explode ao bater;
     * ao tocar o chão o paraquedas fecha e solta o jogador.
     */
    @GameTest(template = "empty16", timeoutTicks = 400)
    public static void planeEjectionOpensParachute(GameTestHelper h) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        PlaneEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(8, 12, 8));
        Player pilot = remotePilot(h);
        pilot.setPos(plane.position());
        pilot.startRiding(plane, true);
        var area = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(40);
        h.runAfterDelay(1, () -> {
            pilot.stopRiding();
            if (!plane.isAbandoned()) h.fail("avião não ficou abandonado");
        });
        h.runAfterDelay(3, () -> {
            var chutes = h.getLevel().getEntitiesOfClass(com.aeroporto.aircraft.ParachuteEntity.class, area);
            if (chutes.isEmpty()) h.fail("paraquedas não abriu");
            else if (pilot.getVehicle() != chutes.get(0)) h.fail("jogador não está no paraquedas");
            if (plane.isRemoved()) h.fail("avião explodiu junto com o pulo");
            pilot.stopRiding();                                                   // tenta soltar no ar
            if (!(pilot.getVehicle() instanceof com.aeroporto.aircraft.ParachuteEntity)) h.fail("soltou o paraquedas no ar");
        });
        h.startSequence()
                .thenWaitUntil(() -> { if (!plane.isRemoved()) h.fail("avião ainda no ar"); })
                .thenExecute(() -> {
                    var chute = (com.aeroporto.aircraft.ParachuteEntity) pilot.getVehicle();
                    if (chute == null) {
                        h.fail("paraquedas sumiu antes de pousar");
                        return;
                    }
                    chute.setPos(chute.getX(), h.absolutePos(new BlockPos(0, 1, 0)).getY() + 0.05, chute.getZ());
                })
                .thenWaitUntil(() -> { if (pilot.isPassenger()) h.fail("ainda pendurado"); })
                .thenSucceed();
    }

    /** Descer do avião no chão (ou perto dele) não abre paraquedas nem abandona o avião. */
    @GameTest(template = "empty8")
    public static void groundExitNoParachute(GameTestHelper h) {
        floor(h);
        PlaneEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 1, 4));
        Player pilot = remotePilot(h);
        pilot.startRiding(plane, true);
        h.runAfterDelay(2, () -> {
            pilot.stopRiding();
            if (plane.isAbandoned()) h.fail("abandonado no chão");
        });
        h.runAfterDelay(5, () -> {
            var area = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(20);
            if (!h.getLevel().getEntitiesOfClass(com.aeroporto.aircraft.ParachuteEntity.class, area).isEmpty()) h.fail("abriu paraquedas no chão");
            if (plane.isRemoved()) h.fail("avião sumiu");
            h.succeed();
        });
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

    /** A bomba abastece a aeronave do mod direto do reservatório. */
    @GameTest(template = "empty8", timeoutTicks = 200)
    public static void pumpRefuelsPlane(GameTestHelper h) {
        floor(h);
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, Aeroporto.FUEL_PUMP.get());
        FuelPumpBlockEntity pump = (FuelPumpBlockEntity) h.getBlockEntity(pos);
        pump.fill(100_000);
        PlaneEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(5, 1, 5));
        plane.setFuel(0);
        int max = plane.spec().maxFuel();
        h.startSequence()
                .thenWaitUntil(() -> { if (plane.getFuel() < max) h.fail("combustível " + plane.getFuel()); })
                .thenExecute(() -> {
                    int used = 100_000 - pump.tankMl();
                    int expected = com.aeroporto.fuel.Avgas.mlFromUnits(max);
                    if (Math.abs(used - expected) > 10) h.fail("gastou " + used + " mL, esperado ~" + expected);
                })
                .thenSucceed();
    }

    /** Destilador: balde de lava vira 50 L de AVGAS, enche 2 galões, sobram 10 L no tanque e o balde volta. */
    @GameTest(template = "empty8", timeoutTicks = 700)
    public static void distillerMakesAvgas(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, Aeroporto.DISTILLER.get());
        var d = (com.aeroporto.block.entity.DistillerBlockEntity) h.getBlockEntity(pos);
        if (d.canPlaceItem(0, new ItemStack(Aeroporto.AVGAS.get()))) h.fail("AVGAS entrou como matéria-prima");
        d.setItem(0, new ItemStack(Items.LAVA_BUCKET));
        d.setItem(1, new ItemStack(Aeroporto.JERRYCAN.get(), 3));
        h.runAfterDelay(20, () -> {
            if (!h.getBlockState(pos).getValue(com.aeroporto.block.DistillerBlock.LIT)) h.fail("não acendeu destilando");
        });
        h.succeedWhen(() -> {
            if (d.getItem(2).getCount() != 2) h.fail("galões cheios: " + d.getItem(2));
            if (d.tankMl() != 10_000) h.fail("tanque: " + d.tankMl());
            if (!d.getItem(0).is(Items.BUCKET)) h.fail("balde não voltou");
            if (d.getItem(1).getCount() != 1) h.fail("galões vazios: " + d.getItem(1));
        });
    }

    /** Aeronave do mod recusa carvão; AVGAS enche e devolve o galão. */
    @GameTest(template = "empty8")
    public static void aircraftOnlyTakesAvgas(GameTestHelper h) {
        floor(h);
        PlaneEntity plane = h.spawn(Aeroporto.PLANE.get(), new BlockPos(4, 1, 4));
        plane.setFuel(0);
        net.minecraft.world.SimpleContainer box = new net.minecraft.world.SimpleContainer(new ItemStack(Items.COAL_BLOCK),
                new ItemStack(Aeroporto.AVGAS.get()));
        if (plane.acceptFuelItem(box, 0)) h.fail("aceitou bloco de carvão");
        if (!plane.acceptFuelItem(box, 1)) h.fail("recusou AVGAS");
        if (plane.getFuel() != com.aeroporto.fuel.Avgas.AIRCRAFT_FUEL) h.fail("combustível " + plane.getFuel());
        if (!box.getItem(1).is(Aeroporto.JERRYCAN.get())) h.fail("galão não voltou");
        h.succeed();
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
            plane.setHealth(27F);                                          // avariada: 60 -> 27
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

    /** Chão de pedra em y = 0 e 1 na área de 16 × 16; as plantas assentam em y = 1. */
    private static BlockPos blueprintGround(GameTestHelper h) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        }
        h.setBlock(new BlockPos(8, 2, 6), Blocks.GRASS);                 // grama alta some sozinha
        return h.absolutePos(new BlockPos(8, 1, 1));
    }

    /** Monta a planta e confere bloco a bloco com o plano. */
    private static com.aeroporto.blueprint.Blueprint.Plan buildsAsPlanned(GameTestHelper h, com.aeroporto.blueprint.Blueprint bp) {
        BlockPos origin = blueprintGround(h);
        List<BlockPos> blocked = bp.build(h.getLevel(), origin, Direction.SOUTH, null);
        if (!blocked.isEmpty()) h.fail(bp + ": bloqueado em " + blocked.get(0));
        var plan = bp.plan(origin, Direction.SOUTH);
        plan.blocks().forEach((pos, state) -> {
            if (h.getLevel().getBlockState(pos) != state) h.fail(bp + ": " + pos + " deveria ser " + state);
        });
        return plan;
    }

    /** Hangar do avião: monta inteiro, cabe a envergadura (vão de 11) e o portão montado abre. */
    @GameTest(template = "empty16", timeoutTicks = 300)
    public static void hangarBlueprint(GameTestHelper h) {
        var plan = buildsAsPlanned(h, com.aeroporto.blueprint.Blueprint.HANGAR);
        BlockPos door = plan.at(0, 3, 0);
        if (!(h.getLevel().getBlockState(door).getBlock() instanceof HangarDoorBlock)) h.fail("sem portão na entrada");
        for (int x = -5; x <= 5; x++) for (int y = 1; y <= 4; y++) {
            if (!h.getLevel().getBlockState(plan.at(x, y, 5)).isAir()) h.fail("vão interno obstruído em x=" + x + " y=" + y);
        }
        if (!h.getLevel().getBlockState(plan.at(4, 7, 4)).is(Aeroporto.HANGAR_LAMP.get())) h.fail("sem luminária");
        HangarDoorScheduler.start(h.getLevel(), door, true);
        h.succeedWhen(() -> {
            BlockState s = h.getLevel().getBlockState(plan.at(0, 1, 0));
            if (!s.getValue(HangarDoorBlock.OPEN)) h.fail("portão não abriu");
        });
    }

    @GameTest(template = "empty16")
    public static void smallHangarBlueprint(GameTestHelper h) {
        var plan = buildsAsPlanned(h, com.aeroporto.blueprint.Blueprint.SMALL_HANGAR);
        for (int x = -3; x <= 3; x++) {
            if (!h.getLevel().getBlockState(plan.at(x, 3, 4)).isAir()) h.fail("vão do rotor obstruído em x=" + x);
        }
        h.succeed();
    }

    /** Heliponto: H no centro, borda com as faixas para fora e farol no canto. */
    @GameTest(template = "empty16")
    public static void helipadBlueprint(GameTestHelper h) {
        var plan = buildsAsPlanned(h, com.aeroporto.blueprint.Blueprint.HELIPAD);
        if (!h.getLevel().getBlockState(plan.at(0, 0, 4)).is(Aeroporto.HELIPAD_H_CENTER.get())) h.fail("sem centro do H");
        BlockState edge = h.getLevel().getBlockState(plan.at(0, 0, 8).offset(0, 0, 0));
        if (!edge.is(Aeroporto.HELIPAD_EDGE.get()) || edge.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING) != Direction.SOUTH) {
            h.fail("borda do fundo não aponta para fora: " + edge);
        }
        if (!h.getLevel().getBlockState(plan.at(4, 1, 8)).is(Aeroporto.HELIPORT_BEACON.get())) h.fail("sem farol");
        h.succeed();
    }

    /** Algo construído no caminho: não monta nada e aponta o bloco. */
    @GameTest(template = "empty16")
    public static void blueprintRefusesObstacle(GameTestHelper h) {
        BlockPos origin = blueprintGround(h);
        h.setBlock(new BlockPos(8, 3, 6), Blocks.COBBLESTONE);
        List<BlockPos> blocked = com.aeroporto.blueprint.Blueprint.HANGAR.build(h.getLevel(), origin, Direction.SOUTH, null);
        if (blocked.size() != 1 || !blocked.get(0).equals(h.absolutePos(new BlockPos(8, 3, 6)))) h.fail("obstáculo não apontado: " + blocked);
        h.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(8, 1, 6));
        h.succeed();
    }

    /** Luzes: saem acesas, o clique apaga (sem luz) e acende de novo. */
    @GameTest(template = "empty8")
    public static void lightsSwitchOnAndOff(GameTestHelper h) {
        BlockPos rel = new BlockPos(3, 2, 3);
        BlockPos pos = h.absolutePos(rel);
        h.setBlock(rel, Aeroporto.HANGAR_LAMP.get());
        BlockState on = h.getLevel().getBlockState(pos);
        if (!on.getValue(com.aeroporto.block.LightBlock.LIT) || on.getLightEmission() != 15) h.fail("não saiu acesa");
        com.aeroporto.block.LightBlock.toggle(h.getLevel(), pos, on);
        if (h.getLevel().getBlockState(pos).getLightEmission() != 0) h.fail("apagada ainda emite luz");
        h.succeedWhen(() -> {
            // (testes vizinhos rodam com luzes acesas por perto; a da própria luminária é 15)
            if (h.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) >= 15) h.fail("ainda ilumina");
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
