package sunthin.surveying;

import java.util.List;
import java.util.Set;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Surveying.MODID, value = Dist.CLIENT)
public final class TotalStationViewClient {
    private TotalStationViewClient() {
    }

    private static boolean active;
    private static BlockPos pos;
    private static BlockPos hiddenPos;
    private static float zoomLevel = 1.0F;
    private static float currentZoom = 1.0F;
    private static boolean scrollbarDragging;
    private static boolean cursorShown;
    private static String azimuthText = "";
    private static String elevationText = "";
    private static String distanceText = "";
    private static boolean measureActive;
    private static long measureStartMillis;
    private static int measureBeepsPlayed;
    private static Vec3 lockTarget;
    private static float lockFromYaw;
    private static float lockFromPitch;
    private static long lockStartMillis;
    private static boolean lockCompleted;
    private static final long LOCK_DURATION_MS = 400L;
    private static Set<BlockPos> syncedInstruments = Set.of();

    private static final float MIN_ZOOM = 1.0F;
    private static final float MAX_ZOOM = 10.0F;
    private static final float ZOOM_STEP = 0.5F;

    private static final int BUTTON_H = 18;
    private static final int BUTTON_MARGIN = 8;

    // Three vertical label columns: 方位角 / 高度角 / 距离.
    private static final String[][] COLUMN_LABELS = {
            {"方", "位", "角"},
            {"高", "度", "角"},
            {"距", "", "离"}
    };

    private static int scopeRight(int guiWidth, int guiHeight) {
        int size = Mth.floor(Math.min(guiWidth, guiHeight) * 1.125F);
        return (guiWidth + size) / 2;
    }

    private static int buttonX(int guiWidth, int guiHeight) {
        return scopeRight(guiWidth, guiHeight) + BUTTON_MARGIN;
    }

    private static int buttonW(int guiWidth, int guiHeight) {
        return guiWidth - scopeRight(guiWidth, guiHeight) - 2 * BUTTON_MARGIN;
    }

    private static int measureButtonY(int guiHeight) {
        return exitButtonY(guiHeight) - BUTTON_H - 4;
    }

    private static int exitButtonY(int guiHeight) {
        return guiHeight - BUTTON_H - 10;
    }

    public static boolean isHidden(BlockPos p) {
        return hiddenPos != null && hiddenPos.equals(p);
    }

    public static boolean isActive() {
        return active;
    }

    public static void onEnter(BlockPos p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        active = true;
        pos = p;
        hiddenPos = p;
        zoomLevel = MIN_ZOOM;
        currentZoom = MIN_ZOOM;
        cursorShown = false;
        lockTarget = null;
        distanceText = "";
        measureActive = false;
        // Un-stick the mouse-bound keys (esp. "use") so the enter right-click's held state
        // can't leak a repeated startUseItem that would re-enter the view after exit.
        resetInteractionKeys();
        mc.player.playSound(SoundEvents.SPYGLASS_USE, 1.0F, 1.0F);
        // Rebuild the section so the block is hidden (skipped by the render mixin).
        level.setSectionDirtyWithNeighbors(p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4);
        // Hide the viewing player's body from the camera.
        mc.player.setInvisible(true);
        // Render the camera from a client-side marker at the block top-face center.
        Marker marker = new Marker(Surveying.CAMERA_MARKER.get(), level);
        marker.moveTo(p.getX() + 0.5, p.getY() + 1.0 - marker.getEyeHeight(), p.getZ() + 0.5, mc.player.getYRot(), mc.player.getXRot());
        mc.setCameraEntity(marker);
    }

    public static void exit() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !active) {
            return;
        }
        active = false;
        hiddenPos = null;
        cursorShown = false;
        lockTarget = null;
        distanceText = "";
        measureActive = false;
        resetInteractionKeys();
        mc.mouseHandler.grabMouse();
        mc.player.playSound(SoundEvents.SPYGLASS_STOP_USING, 1.0F, 1.0F);
        Direction facing = mc.player.getDirection().getAxis() == Direction.Axis.X ? Direction.EAST : Direction.NORTH;
        // Rebuild the section so the block becomes visible again.
        mc.level.setSectionDirtyWithNeighbors(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
        mc.setCameraEntity(null);
        mc.player.setInvisible(false);
        mc.player.connection.send(new SurveyingNetwork.ExitViewPayload(pos, facing));
    }

    // Keep the camera rotation following the player's look (mouse), while the position stays fixed at the block.
    // While locked, smoothly animate the camera toward the sighted prism instead.
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (lockTarget != null) {
            Vec3 dir = lockTarget.subtract(cameraEye()).normalize();
            float targetYaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
            float targetPitch = (float) Math.toDegrees(Math.asin(-dir.y));
            float t = Mth.clamp((System.currentTimeMillis() - lockStartMillis) / (float) LOCK_DURATION_MS, 0.0F, 1.0F);
            float eased = t * t * (3.0F - 2.0F * t);
            event.setYaw(lockFromYaw + Mth.wrapDegrees(targetYaw - lockFromYaw) * eased);
            event.setPitch(Mth.lerp(eased, lockFromPitch, targetPitch));
            return;
        }
        float partial = (float) event.getPartialTick();
        event.setYaw(mc.player.getViewYRot(partial));
        event.setPitch(mc.player.getViewXRot(partial));
    }

    // Apply the manual zoom (FOV = base / zoomLevel).
    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (active) {
            event.setFOV(event.getFOV() / currentZoom);
        }
    }

    private static Vec3 cameraEye() {
        return new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
    }

    // 开始测距：2 秒内播放 4 次按键音，结束后才更新距离。
    private static void startMeasure() {
        measureActive = true;
        measureStartMillis = System.currentTimeMillis();
        measureBeepsPlayed = 0;
    }

    private static void startLock(Vec3 target) {
        Minecraft mc = Minecraft.getInstance();
        lockTarget = target;
        lockFromYaw = mc.player.getYRot();
        lockFromPitch = mc.player.getXRot();
        lockStartMillis = System.currentTimeMillis();
        lockCompleted = false;
    }

    // 解除锁定：把玩家朝向同步到当前锁定视角，避免镜头跳变，然后清掉锁定目标。
    private static void unlock() {
        Minecraft mc = Minecraft.getInstance();
        if (lockTarget != null && mc.player != null) {
            Vec3 dir = lockTarget.subtract(cameraEye()).normalize();
            float targetYaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
            float targetPitch = (float) Math.toDegrees(Math.asin(-dir.y));
            float t = Mth.clamp((System.currentTimeMillis() - lockStartMillis) / (float) LOCK_DURATION_MS, 0.0F, 1.0F);
            float eased = t * t * (3.0F - 2.0F * t);
            mc.player.setYRot(lockFromYaw + Mth.wrapDegrees(targetYaw - lockFromYaw) * eased);
            mc.player.setXRot(Mth.lerp(eased, lockFromPitch, targetPitch));
        }
        lockTarget = null;
        lockCompleted = false;
    }

    // Attempts to lock onto a prism under the camera center (or the block directly above it).
    private static boolean tryLockPrism(Minecraft mc) {
        if (lockTarget != null) {
            return false;
        }
        ClientLevel level = mc.level;
        if (level == null) {
            return false;
        }
        Vec3 eye = cameraEye();
        Vec3 dir = mc.player.getViewVector(1.0F);
        BlockPos prismPos = findPrism(mc, level, eye, dir);
        if (prismPos == null) {
            return false;
        }
        if (!isPrismFacingView(level, eye, prismPos)) {
            return false;
        }
        Vec3 target = new Vec3(prismPos.getX() + 0.5, prismPos.getY() + 1.0, prismPos.getZ() + 0.5);
        if (hasObstruction(level, eye, target)) {
            return false;
        }
        startLock(target);
        return true;
    }

    // 判定棱镜是否面朝视界：棱镜朝向需在"视界方向的相反方向"±45°内。
    private static boolean isPrismFacingView(ClientLevel level, Vec3 eye, BlockPos prismPos) {
        int rotation = level.getBlockState(prismPos).getValue(PrismBlock.ROTATION);
        double prismFacing = rotation * 45.0;
        double dx = prismPos.getX() + 0.5 - eye.x;
        double dz = prismPos.getZ() + 0.5 - eye.z;
        double viewAzimuth = Math.toDegrees(Math.atan2(dx, -dz));
        double opposite = ((viewAzimuth + 180.0) % 360.0 + 360.0) % 360.0;
        double diff = Math.abs(prismFacing - opposite) % 360.0;
        diff = Math.min(diff, 360.0 - diff);
        return diff <= 45.0 + 1.0E-6;
    }

    // 视线阻挡判定：全站仪到棱镜之间不能有不透明方块或未隐形实体。
    private static boolean hasObstruction(ClientLevel level, Vec3 from, Vec3 to) {
        return hasBlockObstruction(level, from, to) || hasEntityObstruction(level, from, to);
    }

    private static boolean hasBlockObstruction(ClientLevel level, Vec3 from, Vec3 to) {
        Vec3 dir = to.subtract(from);
        double dist = dir.length();
        if (dist < 1.0E-6) {
            return false;
        }
        dir = dir.scale(1.0 / dist);

        int x = Mth.floor(from.x);
        int y = Mth.floor(from.y);
        int z = Mth.floor(from.z);
        int stepX = dir.x > 0 ? 1 : (dir.x < 0 ? -1 : 0);
        int stepY = dir.y > 0 ? 1 : (dir.y < 0 ? -1 : 0);
        int stepZ = dir.z > 0 ? 1 : (dir.z < 0 ? -1 : 0);
        double tMaxX = stepX != 0 ? (stepX > 0 ? (x + 1 - from.x) : (from.x - x)) / Math.abs(dir.x) : Double.MAX_VALUE;
        double tMaxY = stepY != 0 ? (stepY > 0 ? (y + 1 - from.y) : (from.y - y)) / Math.abs(dir.y) : Double.MAX_VALUE;
        double tMaxZ = stepZ != 0 ? (stepZ > 0 ? (z + 1 - from.z) : (from.z - z)) / Math.abs(dir.z) : Double.MAX_VALUE;
        double tDeltaX = stepX != 0 ? 1.0 / Math.abs(dir.x) : Double.MAX_VALUE;
        double tDeltaY = stepY != 0 ? 1.0 / Math.abs(dir.y) : Double.MAX_VALUE;
        double tDeltaZ = stepZ != 0 ? 1.0 / Math.abs(dir.z) : Double.MAX_VALUE;

        double t = 0.0;
        while (t < dist) {
            BlockPos cell = new BlockPos(x, y, z);
            if (level.getBlockState(cell).canOcclude()) {
                return true;
            }
            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                x += stepX;
                t = tMaxX;
                tMaxX += tDeltaX;
            } else if (tMaxY < tMaxZ) {
                y += stepY;
                t = tMaxY;
                tMaxY += tDeltaY;
            } else {
                z += stepZ;
                t = tMaxZ;
                tMaxZ += tDeltaZ;
            }
        }
        return false;
    }

    private static boolean hasEntityObstruction(ClientLevel level, Vec3 from, Vec3 to) {
        Minecraft mc = Minecraft.getInstance();
        var camera = mc.getCameraEntity();
        AABB rayBox = new AABB(from, to).inflate(1.0);
        return ProjectileUtil.getEntityHitResult(level, null, from, to, rayBox, e -> e != camera && !e.isInvisible()) != null;
    }

    public static void onSyncInstruments(List<BlockPos> instruments) {
        syncedInstruments = Set.copyOf(instruments);
    }

    // 用服务端同步过来的仪器坐标定位棱镜，逐个做"完整方块"射线相交，取最近命中。
    private static BlockPos findPrism(Minecraft mc, ClientLevel level, Vec3 eye, Vec3 dir) {
        double reach = mc.options.renderDistance().get() * 16.0;
        BlockPos best = null;
        double bestT = Double.MAX_VALUE;
        for (BlockPos pos : syncedInstruments) {
            if (!level.getBlockState(pos).is(Surveying.PRISM.get())) {
                continue;
            }
            double t = rayCellEnter(eye, dir, pos);
            double tAbove = rayCellEnter(eye, dir, pos.above());
            if (tAbove >= 0 && (t < 0 || tAbove < t)) {
                t = tAbove;
            }
            if (t >= 0 && t <= reach && t < bestT) {
                bestT = t;
                best = pos;
            }
        }
        return best;
    }

    // 射线与"完整方块"（1×1×1 AABB）相交，返回射线进入该格的距离；不相交返回 -1。
    private static double rayCellEnter(Vec3 eye, Vec3 dir, BlockPos cell) {
        double t0 = 0.0;
        double t1 = Double.POSITIVE_INFINITY;
        double[] o = {eye.x, eye.y, eye.z};
        double[] d = {dir.x, dir.y, dir.z};
        double[] lo = {cell.getX(), cell.getY(), cell.getZ()};
        double[] hi = {cell.getX() + 1.0, cell.getY() + 1.0, cell.getZ() + 1.0};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1.0E-9) {
                if (o[i] < lo[i] || o[i] > hi[i]) {
                    return -1.0;
                }
            } else {
                double inv = 1.0 / d[i];
                double tNear = (lo[i] - o[i]) * inv;
                double tFar = (hi[i] - o[i]) * inv;
                if (tNear > tFar) {
                    double tmp = tNear;
                    tNear = tFar;
                    tFar = tmp;
                }
                t0 = Math.max(t0, tNear);
                t1 = Math.min(t1, tFar);
                if (t0 > t1) {
                    return -1.0;
                }
            }
        }
        if (t1 < 0) {
            return -1.0;
        }
        return t0 >= 0 ? t0 : 0.0;
    }

    // Scroll wheel: up zooms in, down zooms out.
    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!active) {
            return;
        }
        double delta = event.getScrollDeltaY();
        if (delta < 0) {
            zoomIn();
            event.setCanceled(true);
        } else if (delta > 0) {
            zoomOut();
            event.setCanceled(true);
        }
    }

    // Left-click: with the cursor shown it clicks the HUD buttons; with the cursor hidden
    // (camera movable) it attempts to lock onto a sighted prism. Right-click toggles the cursor.
    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        // Right-click toggles the mouse cursor; cancel so the game does not auto re-grab the mouse.
        if (event.getButton() == 1) {
            if (event.getAction() == GLFW.GLFW_PRESS) {
                toggleCursor();
            }
            event.setCanceled(true);
            return;
        }
        if (event.getButton() != 0) {
            return;
        }
        if (event.getAction() == GLFW.GLFW_PRESS) {
            if (cursorShown) {
                double mouseX = guiMouseX(mc);
                double mouseY = guiMouseY(mc);
                int guiWidth = mc.getWindow().getGuiScaledWidth();
                int guiHeight = mc.getWindow().getGuiScaledHeight();
                if (isInExitButton(mouseX, mouseY, guiWidth, guiHeight)) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F));
                    exit();
                } else if (isInMeasureButton(mouseX, mouseY, guiWidth, guiHeight)) {
                    if (lockTarget != null && !measureActive) {
                        startMeasure();
                    }
                } else if (isOverScrollbar(mouseX, mouseY, guiHeight)) {
                    scrollbarDragging = true;
                    setZoomFromMouse(mouseY, guiHeight);
                }
                event.setCanceled(true);
            } else if (lockTarget != null && lockCompleted) {
                unlock();
                event.setCanceled(true);
            } else if (tryLockPrism(mc)) {
                event.setCanceled(true);
            }
        } else if (event.getAction() == GLFW.GLFW_RELEASE) {
            if (scrollbarDragging) {
                scrollbarDragging = false;
            }
            event.setCanceled(true);
        }
    }

    // Freeze the player's movement while in the view.
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!active) {
            return;
        }
        var input = event.getInput();
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
        // setCameraEntity makes isControlledCamera() false, so xxa/zza stop being copied from
        // input and keep stale values that would still move the player. Freeze the entity directly.
        var player = event.getEntity();
        player.xxa = 0.0F;
        player.zza = 0.0F;
        player.setJumping(false);
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void resetInteractionKeys() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.keyAttack.setDown(false);
        mc.options.keyUse.setDown(false);
        mc.options.keyPickItem.setDown(false);
    }

    // Block attacking, using and pick-block while in the view.
    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (active) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    // Consume all key mapping clicks (drop, perspective, inventory, hotbar, etc.), clear sprint,
    // and force first-person camera while in the view.
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (!active) {
            return;
        }
        // 锁定过渡完成时：标记为已锁定并播放按键音。
        if (lockTarget != null && !lockCompleted && System.currentTimeMillis() - lockStartMillis >= LOCK_DURATION_MS) {
            lockCompleted = true;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F));
        }
        // 测距过程：2 秒内播放 4 次按键音，结束后才更新距离。
        if (measureActive) {
            long elapsed = System.currentTimeMillis() - measureStartMillis;
            while (measureBeepsPlayed < 4 && elapsed >= measureBeepsPlayed * 500L) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F));
                measureBeepsPlayed++;
            }
            if (elapsed >= 2000L) {
                measureActive = false;
                if (lockTarget != null) {
                    distanceText = String.format("%.2f", lockTarget.distanceTo(cameraEye()));
                }
            }
        }
        currentZoom = Mth.lerp(0.2F, currentZoom, zoomLevel);
        if (scrollbarDragging) {
            setZoomFromMouse(guiMouseY(mc), mc.getWindow().getGuiScaledHeight());
        }
        for (KeyMapping mapping : mc.options.keyMappings) {
            while (mapping.consumeClick()) {
            }
        }
        mc.player.setSprinting(false);
        if (mc.options.getCameraType() != CameraType.FIRST_PERSON) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    // Hide the player's hand while in the view.
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (active) {
            event.setCanceled(true);
        }
    }

    // Block opening any GUI (inventory, chat, etc.) while in the view — only looking is allowed.
    @SubscribeEvent
    public static void onScreenOpen(ScreenEvent.Opening event) {
        if (active) {
            event.setCanceled(true);
        }
    }

    // Escape exits the view.
    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (!active || event.getKey() != GLFW.GLFW_KEY_ESCAPE || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        exit();
    }

    private static void zoomIn() {
        if (zoomLevel < MAX_ZOOM) {
            zoomLevel = Math.min(zoomLevel + ZOOM_STEP, MAX_ZOOM);
            Minecraft.getInstance().player.playSound(SoundEvents.SPYGLASS_USE, 1.0F, 1.0F);
        }
    }

    private static void zoomOut() {
        if (zoomLevel > MIN_ZOOM) {
            zoomLevel = Math.max(zoomLevel - ZOOM_STEP, MIN_ZOOM);
            Minecraft.getInstance().player.playSound(SoundEvents.SPYGLASS_STOP_USING, 1.0F, 1.0F);
        }
    }

    private static void toggleCursor() {
        Minecraft mc = Minecraft.getInstance();
        cursorShown = !cursorShown;
        if (cursorShown) {
            mc.mouseHandler.releaseMouse();
        } else {
            mc.mouseHandler.grabMouse();
        }
    }

    private static double guiMouseX(Minecraft mc) {
        return mc.mouseHandler.xpos() * (double) mc.getWindow().getGuiScaledWidth() / (double) mc.getWindow().getScreenWidth();
    }

    private static double guiMouseY(Minecraft mc) {
        return mc.mouseHandler.ypos() * (double) mc.getWindow().getGuiScaledHeight() / (double) mc.getWindow().getScreenHeight();
    }

    private static int trackTop(int guiHeight) {
        return guiHeight / 4;
    }

    private static int trackBottom(int guiHeight) {
        return guiHeight * 3 / 4;
    }

    private static boolean isOverScrollbar(double mouseX, double mouseY, int guiHeight) {
        return mouseX >= 4 && mouseX <= 30 && mouseY >= trackTop(guiHeight) - 16 && mouseY <= trackBottom(guiHeight) + 16;
    }

    private static void setZoomFromMouse(double mouseY, int guiHeight) {
        int top = trackTop(guiHeight);
        int bottom = trackBottom(guiHeight);
        float t = (float) ((mouseY - top) / (double) (bottom - top));
        t = Mth.clamp(t, 0.0F, 1.0F);
        zoomLevel = MIN_ZOOM + t * (MAX_ZOOM - MIN_ZOOM);
    }

    private static final ResourceLocation SPYGLASS_SCOPE = ResourceLocation.withDefaultNamespace("textures/misc/spyglass_scope.png");
    private static final ResourceLocation SLIDER_HANDLE = ResourceLocation.withDefaultNamespace("widget/slider_handle");
    private static final ResourceLocation BUTTON_SPRITE = ResourceLocation.withDefaultNamespace("widget/button");

    private static void renderScope(GuiGraphics graphics, float scopeScale) {
        float f = (float) Math.min(graphics.guiWidth(), graphics.guiHeight());
        float f1 = Math.min((float) graphics.guiWidth() / f, (float) graphics.guiHeight() / f) * scopeScale;
        int i = Mth.floor(f * f1);
        int j = Mth.floor(f * f1);
        int k = (graphics.guiWidth() - i) / 2;
        int l = (graphics.guiHeight() - j) / 2;
        int i1 = k + i;
        int j1 = l + j;
        RenderSystem.enableBlend();
        graphics.blit(SPYGLASS_SCOPE, k, l, -90, 0.0F, 0.0F, i, j, i, j);
        RenderSystem.disableBlend();
        graphics.fill(RenderType.guiOverlay(), 0, j1, graphics.guiWidth(), graphics.guiHeight(), -90, -16777216);
        graphics.fill(RenderType.guiOverlay(), 0, 0, graphics.guiWidth(), l, -90, -16777216);
        graphics.fill(RenderType.guiOverlay(), 0, l, k, j1, -90, -16777216);
        graphics.fill(RenderType.guiOverlay(), i1, l, graphics.guiWidth(), j1, -90, -16777216);
    }

    private static void renderScrollbar(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        int guiHeight = graphics.guiHeight();
        int top = trackTop(guiHeight);
        int bottom = trackBottom(guiHeight);
        // 滚动条水平居中于 "1倍"/"10倍" 标签。
        String minLabel = Component.translatable("hud.surveying.zoom_min").getString();
        String maxLabel = Component.translatable("hud.surveying.zoom_max").getString();
        int labelX = 18;
        int center = labelX + Math.max(mc.font.width(minLabel), mc.font.width(maxLabel)) / 2;
        // Track (thin light gray line, visible on black).
        graphics.fill(RenderType.guiOverlay(), center - 1, top, center + 1, bottom, -90, 0xFFA0A0A0);
        // Knob (thin handle, matching the vanilla slider handle).
        float t = (zoomLevel - MIN_ZOOM) / (MAX_ZOOM - MIN_ZOOM);
        int knobTop = Math.round(top + t * (bottom - top)) - 8;
        graphics.blitSprite(SLIDER_HANDLE, center - 4, knobTop, 8, 16);
        // Labels（居中，且竖直上离滚动块稍远，避免重合）.
        graphics.drawString(mc.font, minLabel, center - mc.font.width(minLabel) / 2, top - 20, 0xFFFFFF);
        graphics.drawString(mc.font, maxLabel, center - mc.font.width(maxLabel) / 2, bottom + 12, 0xFFFFFF);
    }

    // 竖排显示棱镜锁定状态，位于倍数滚动条右侧的黑色遮罩内，垂直居中。
    private static void renderLockStatus(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        boolean locked = lockTarget != null && lockCompleted;
        int x = 42;
        if (isChineseUi()) {
            String text = locked ? "棱镜 已锁定" : "棱镜 未锁定";
            int step = 11;
            int startY = graphics.guiHeight() / 2 - ((text.length() - 1) * step) / 2 - mc.font.lineHeight / 2;
            for (int i = 0; i < text.length(); i++) {
                int color = (locked && i >= 3) ? 0x55FF55 : 0xFFFFFF;
                graphics.drawString(mc.font, String.valueOf(text.charAt(i)), x, startY + i * step, color);
            }
        } else {
            // English: "Prism" above "Locked"/"Unlocked", horizontal and left-aligned.
            String prism = Component.translatable("hud.surveying.prism").getString();
            String state = Component.translatable(locked ? "hud.surveying.locked" : "hud.surveying.unlocked").getString();
            int gap = 2;
            int totalH = mc.font.lineHeight * 2 + gap;
            int startY = graphics.guiHeight() / 2 - totalH / 2;
            graphics.drawString(mc.font, prism, x, startY, 0xFFFFFF);
            graphics.drawString(mc.font, state, x, startY + mc.font.lineHeight + gap, locked ? 0x55FF55 : 0xFFFFFF);
        }
    }

    private static boolean isChineseUi() {
        return Minecraft.getInstance().options.languageCode.startsWith("zh");
    }

    // Rotate an English label 90° clockwise so it reads top-to-bottom, spanning exactly
    // targetHeight pixels (top and bottom aligned with the other columns). The glyph column
    // is centered on the value column; shorter words get extra letter spacing to fill the height.
    private static void renderRotatedLabel(GuiGraphics graphics, String text, int columnLeft, int bottomY, int targetHeight, int color) {
        Minecraft mc = Minecraft.getInstance();
        int len = text.length();
        int wordWidth = mc.font.width(text);
        float spacing = len > 1 ? (targetHeight - wordWidth) / (float) (len - 1) : 0.0F;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(columnLeft + 7, bottomY - targetHeight, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(90.0F));
        float x = 0.0F;
        for (int i = 0; i < len; i++) {
            graphics.drawString(mc.font, String.valueOf(text.charAt(i)), Math.round(x), 0, color);
            x += mc.font.width(String.valueOf(text.charAt(i))) + spacing;
        }
        pose.popPose();
    }

    private static void renderViewHud(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        int guiWidth = graphics.guiWidth();
        int guiHeight = graphics.guiHeight();
        int right = scopeRight(guiWidth, guiHeight);
        // Three vertical label columns, evenly spaced and centered in the right black area.
        int colW = 6;
        float gap = (guiWidth - right - 3 * colW) / 4.0F;
        int baseY = 14;
        int valueY = baseY + 3 * 11 + 6;
        if (isChineseUi()) {
            // Chinese labels: char-by-char vertical (距离 keeps a blank middle slot so 离 aligns with 角).
            for (int c = 0; c < 3; c++) {
                int x = Math.round(right + gap * (c + 1) + colW * c);
                for (int r = 0; r < 3; r++) {
                    graphics.drawString(mc.font, COLUMN_LABELS[c][r], x, baseY + r * 11, 0xFFFFFF);
                }
            }
        } else {
            // English labels: rotate each word 90° (top-to-bottom), all spanning the same height so
            // their tops and bottoms line up; shorter words get extra letter spacing to fill it.
            String[] labels = {
                    Component.translatable("hud.surveying.azimuth").getString(),
                    Component.translatable("hud.surveying.elevation").getString(),
                    Component.translatable("hud.surveying.distance").getString()
            };
            int maxWidth = 0;
            for (String label : labels) {
                maxWidth = Math.max(maxWidth, mc.font.width(label));
            }
            for (int c = 0; c < 3; c++) {
                int x = Math.round(right + gap * (c + 1) + colW * c);
                renderRotatedLabel(graphics, labels[c], x, valueY, maxWidth, 0xFFFFFF);
            }
        }
        // Live values: recompute only while the camera can move (mouse grabbed); freeze otherwise.
        if (mc.player != null && !cursorShown) {
            double azimuth = ((mc.player.getYRot() - 180.0) % 360.0 + 360.0) % 360.0;
            double elevation = -mc.player.getXRot();
            azimuthText = toDms(azimuth);
            elevationText = toDms(elevation);
        }
        for (int c = 0; c < 3; c++) {
            int x = Math.round(right + gap * (c + 1) + colW * c);
            String value = c == 0 ? azimuthText : c == 1 ? elevationText : distanceText;
            // Values are shown vertically (one character per row), matching the vertical labels.
            for (int r = 0; r < value.length(); r++) {
                graphics.drawString(mc.font, String.valueOf(value.charAt(r)), x, valueY + r * 11, 0xFFFFFF);
            }
        }
        // Buttons, at the bottom edge of the black mask.
        int btnW = buttonW(guiWidth, guiHeight);
        renderButton(graphics, Component.translatable("hud.surveying.measure").getString(), buttonX(guiWidth, guiHeight), measureButtonY(guiHeight), btnW);
        renderButton(graphics, Component.translatable("hud.surveying.exit").getString(), buttonX(guiWidth, guiHeight), exitButtonY(guiHeight), btnW);
    }

    // Format an angle in decimal degrees as "xxx°xx'" (degrees + minutes, rounded to the nearest minute).
    private static String toDms(double degrees) {
        boolean negative = degrees < 0;
        double abs = Math.abs(degrees);
        int totalMin = (int) Math.round(abs * 60.0);
        int deg = totalMin / 60;
        int min = totalMin % 60;
        return (negative ? "-" : "") + deg + "°" + String.format("%02d", min) + "'";
    }

    private static void renderButton(GuiGraphics graphics, String label, int x, int y, int w) {
        Minecraft mc = Minecraft.getInstance();
        graphics.blitSprite(BUTTON_SPRITE, x, y, w, BUTTON_H);
        graphics.drawCenteredString(mc.font, label, x + w / 2, y + (BUTTON_H - 8) / 2, 0xFFFFFF);
    }

    private static boolean isInExitButton(double mouseX, double mouseY, int guiWidth, int guiHeight) {
        int x = buttonX(guiWidth, guiHeight);
        int y = exitButtonY(guiHeight);
        int w = buttonW(guiWidth, guiHeight);
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + BUTTON_H;
    }

    private static boolean isInMeasureButton(double mouseX, double mouseY, int guiWidth, int guiHeight) {
        int x = buttonX(guiWidth, guiHeight);
        int y = measureButtonY(guiHeight);
        int w = buttonW(guiWidth, guiHeight);
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + BUTTON_H;
    }

    @EventBusSubscriber(modid = Surveying.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class GuiLayers {
        @SubscribeEvent
        public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(
                    ResourceLocation.fromNamespaceAndPath(Surveying.MODID, "total_station_view"),
                    (graphics, deltaTracker) -> {
                        if (!active) {
                            return;
                        }
                        renderScope(graphics, 1.125F);
                        renderScrollbar(graphics);
                        renderLockStatus(graphics);
                        renderViewHud(graphics);
                    }
            );
        }
    }
}
