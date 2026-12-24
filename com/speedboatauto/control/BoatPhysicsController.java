package com.speedboatauto.control;

import com.speedboatauto.SpeedboatAutoMod;
import com.speedboatauto.config.SpeedboatConfig;
import com.speedboatauto.track.RacingLineOptimizer;
import com.speedboatauto.track.TrackScanner;
import com.speedboatauto.track.TrackSlice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_10255;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_2561;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_3532;
import net.minecraft.class_638;
import net.minecraft.class_746;
import org.lwjgl.glfw.GLFW;

public class BoatPhysicsController {
   private static final double FAR_TELEPORT_STOP_DIST = 100.0;
   private final SpeedboatConfig config;
   private final TrackScanner scanner = new TrackScanner();
   private BoatPhysicsController.State state = BoatPhysicsController.State.IDLE;
   private List<RacingLineOptimizer.PathNode> currentPath = List.of();
   private List<class_243> avoidedObstacles = List.of();
   private double savedStartDirX = 0.0;
   private double savedStartDirZ = 1.0;
   private double forwardDirX = 0.0;
   private double forwardDirZ = 1.0;
   private class_243 lastPlayerPos = null;
   private class_243 lastBoatPos = null;
   private int lastBoatEntityId = -1;
   private boolean wasInBoat = false;
   private boolean manuallyStoppedInThisBoat = false;
   private boolean playerPressedSneakLastTick = false;
   private class_243 lastScanPos = null;
   private int ticksSinceScan = 99;
   private int teleportSettleTicks = 0;
   private float lastBoatYaw = 0.0F;
   private double measuredOmega = 0.0;
   private boolean hasYawSample = false;
   private double smoothedTargetYaw = 0.0;
   private boolean hasTargetYaw = false;
   private double yawIntegral = 0.0;
   private int lastSteerCmd = 0;
   private int ticksSinceSteerChange = 10;
   private int pureWSettleTicks = 0;
   private double lockedPassSide = 0.0;
   private int passLockTimer = 0;
   private double smoothedAvoidOffset = 0.0;
   private int tickCounter = 0;
   private int stuckTicks = 0;
   private int recoveryTicks = 0;
   private int recoveryPhase = 0;
   private int recoveryCooldown = 0;
   private double lastSpeedBps = 0.0;
   private class_243 lastVelocity = null;
   private class_243 estimatedAcceleration = class_243.field_1353;
   private boolean npcModeArmed = false;
   private boolean boostWindow = false;
   private int boostTicksSinceLast = 0;
   private int boostPulseTicks = 0;
   private boolean outW;
   private boolean outA;
   private boolean outS;
   private boolean outD;
   private String activeMechanic = "STANDBY";
   private double currentSpeedBps = 0.0;
   private double currentSlipDeg = 0.0;
   private double targetYawDeg = 0.0;
   private class_243 activeTargetPoint = null;

   public BoatPhysicsController(SpeedboatConfig config) {
      this.config = config;
   }

   public boolean isActive() {
      return this.state != BoatPhysicsController.State.IDLE;
   }

   public BoatPhysicsController.State getState() {
      return this.state;
   }

   public List<RacingLineOptimizer.PathNode> getCurrentPath() {
      return this.currentPath;
   }

   public List<class_243> getAvoidedObstacles() {
      return this.avoidedObstacles;
   }

   public class_243 getActiveTargetPoint() {
      return this.activeTargetPoint;
   }

   public boolean isPressingW() {
      return this.outW;
   }

   public boolean isPressingA() {
      return this.outA;
   }

   public boolean isPressingS() {
      return this.outS;
   }

   public boolean isPressingD() {
      return this.outD;
   }

   public String getActiveMechanic() {
      return this.activeMechanic;
   }

   public double getCurrentSpeedBps() {
      return this.currentSpeedBps;
   }

   public double getCurrentSlipDeg() {
      return this.currentSlipDeg;
   }

   public double getTargetYawDeg() {
      return this.targetYawDeg;
   }

   public class_243 getEstimatedAcceleration() {
      return this.estimatedAcceleration;
   }

   public boolean isBoostWindow() {
      return this.boostWindow;
   }

   public boolean isNpcModeArmed() {
      return this.npcModeArmed;
   }

   public void onNpcRightClick(class_310 client, class_1297 target) {
      if (client != null && client.field_1724 != null && target instanceof class_1309) {
         if (this.state == BoatPhysicsController.State.IDLE && !this.npcModeArmed) {
            if (client.field_1724.method_5854() instanceof class_10255 boat) {
               this.manuallyStoppedInThisBoat = false;
               this.npcModeArmed = false;
               this.engageFromBoat(client, boat, false);
               client.field_1724.method_7353(class_2561.method_43470("§b[QUANTUM] NPC LINK ESTABLISHED — RACING"), true);
            } else {
               this.npcModeArmed = true;
               this.manuallyStoppedInThisBoat = false;
               client.field_1724
                  .method_7353(class_2561.method_43470("§b[QUANTUM] NPC LINK ARMED — ENTER YOUR BOAT TO START. RIGHT-CLICK AN NPC AGAIN TO CANCEL."), true);
            }
         } else {
            this.npcModeArmed = false;
            this.manuallyStoppedInThisBoat = true;
            this.stop(client, "§c[QUANTUM] NPC AUTOPILOT DISENGAGED");
         }
      }
   }

   private boolean physicalDrivingInput(class_310 client) {
      if (client != null && client.method_22683() != null) {
         long window = client.method_22683().method_4490();
         return GLFW.glfwGetKey(window, 87) == 1 || GLFW.glfwGetKey(window, 65) == 1 || GLFW.glfwGetKey(window, 83) == 1 || GLFW.glfwGetKey(window, 68) == 1;
      } else {
         return false;
      }
   }

   private void updateAcceleration(class_243 velocity) {
      if (this.lastVelocity == null) {
         this.lastVelocity = velocity;
         this.estimatedAcceleration = class_243.field_1353;
      } else {
         class_243 raw = velocity.method_1020(this.lastVelocity).method_1021(400.0);
         if (!(raw.method_1033() > 95.0) && Double.isFinite(raw.field_1352) && Double.isFinite(raw.field_1350)) {
            class_243 bounded = new class_243(
               class_3532.method_15350(raw.field_1352, -65.0, 65.0),
               class_3532.method_15350(raw.field_1351, -65.0, 65.0),
               class_3532.method_15350(raw.field_1350, -65.0, 65.0)
            );
            this.estimatedAcceleration = this.estimatedAcceleration.method_1021(0.68).method_1019(bounded.method_1021(0.32));
         } else {
            this.estimatedAcceleration = class_243.field_1353;
         }

         this.lastVelocity = velocity;
      }
   }

   private void tryAutoBoost(class_310 client, class_10255 boat) {
      if (client != null && client.field_1690 != null) {
         if (this.boostTicksSinceLast < 100) {
            this.boostTicksSinceLast++;
         }

         if (this.config.autoBoostUse
            && this.state == BoatPhysicsController.State.RACING
            && this.boostWindow
            && this.boostTicksSinceLast >= 100
            && !this.isPhysicalShiftDown(client)
            && client.field_1755 == null
            && !boat.field_5976) {
            if (!this.isBoostTrajectorySafe(client, boat)) {
               this.activeMechanic = "BOOST HELD — LINE UNSAFE";
            } else {
               client.field_1690.field_1832.method_23481(true);
               this.boostPulseTicks = 1;
               this.boostTicksSinceLast = 0;
               this.activeMechanic = "SHIFT BOOST PULSE";
            }
         }
      }
   }

   private boolean isPhysicalShiftDown(class_310 client) {
      if (client != null && client.method_22683() != null) {
         long window = client.method_22683().method_4490();
         return GLFW.glfwGetKey(window, 340) == 1 || GLFW.glfwGetKey(window, 344) == 1;
      } else {
         return false;
      }
   }

   private boolean isBoostTrajectorySafe(class_310 client, class_10255 boat) {
      if (this.currentPath.size() >= 8 && this.estimatedAcceleration != null) {
         class_243 pos = boat.method_19538();
         class_243 vel = boat.method_18798();
         double yaw = Math.toRadians((double)boat.method_36454());
         double noseX = -Math.sin(yaw);
         double noseZ = Math.cos(yaw);
         int nearest = 0;
         double nearestD2 = Double.MAX_VALUE;
         int searchEnd = Math.min(this.currentPath.size(), 24);

         for (int i = 0; i < searchEnd; i++) {
            RacingLineOptimizer.PathNode n = this.currentPath.get(i);
            double dx = n.x - pos.field_1352;
            double dz = n.z - pos.field_1350;
            double d2 = dx * dx + dz * dz;
            if (d2 < nearestD2) {
               nearestD2 = d2;
               nearest = i;
            }
         }

         for (class_1297 e : client.field_1687.method_18112()) {
            if (e != boat && e.method_5805() && !boat.method_5626(e) && (e instanceof class_10255 || e instanceof class_1657)) {
               class_243 delta = e.method_19538().method_1020(pos);
               double forward = delta.field_1352 * noseX + delta.field_1350 * noseZ;
               double lateral = Math.abs(delta.field_1352 * noseZ - delta.field_1350 * noseX);
               if (forward > 0.0 && forward < 10.0 && lateral < 3.2) {
                  return false;
               }
            }
         }

         double assumedBoostAccel = 7.0;
         double boostDuration = 0.45;
         int sample = 1;

         while (sample <= 4) {
            double t = (double)sample * 0.25;
            double boostTime = Math.min(t, boostDuration);
            double boostDistance = 0.5 * assumedBoostAccel * boostTime * boostTime + assumedBoostAccel * boostDuration * Math.max(0.0, t - boostDuration);
            double px = pos.field_1352 + vel.field_1352 * 20.0 * t + 0.5 * this.estimatedAcceleration.field_1352 * t * t + noseX * boostDistance;
            double pz = pos.field_1350 + vel.field_1350 * 20.0 * t + 0.5 * this.estimatedAcceleration.field_1350 * t * t + noseZ * boostDistance;
            int best = -1;
            double bestD2 = Double.MAX_VALUE;
            int from = Math.max(0, nearest - 1);
            int to = Math.min(this.currentPath.size(), nearest + 34);

            for (int ix = from; ix < to; ix++) {
               RacingLineOptimizer.PathNode n = this.currentPath.get(ix);
               double dx = n.x - px;
               double dz = n.z - pz;
               double d2 = dx * dx + dz * dz;
               if (d2 < bestD2) {
                  bestD2 = d2;
                  best = ix;
               }
            }

            if (best >= 0 && !(bestD2 > 36.0)) {
               RacingLineOptimizer.PathNode n = this.currentPath.get(best);
               double lateral = (px - n.centerX) * n.rightX + (pz - n.centerZ) * n.rightZ;
               double safeLeft = Math.max(0.0, -n.leftSafeOffset - 0.4);
               double safeRight = Math.max(0.0, n.rightSafeOffset - 0.4);
               if (!(lateral < -safeLeft) && !(lateral > safeRight)) {
                  sample++;
                  continue;
               }

               return false;
            }

            return false;
         }

         double boostedSpeed = this.currentSpeedBps + 4.5;
         double distance = 0.0;

         for (int ixx = nearest + 1; ixx < Math.min(this.currentPath.size(), nearest + 20); ixx++) {
            RacingLineOptimizer.PathNode a = this.currentPath.get(ixx - 1);
            RacingLineOptimizer.PathNode b = this.currentPath.get(ixx);
            distance += Math.hypot(b.x - a.x, b.z - a.z);
            double target = b.targetSpeedBps;
            if (target + 2.0 < boostedSpeed) {
               double brakingDistance = (boostedSpeed * boostedSpeed - target * target) / 36.0;
               if (distance < brakingDistance + 3.0) {
                  return false;
               }
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public void toggle(class_310 client) {
      if (this.npcModeArmed && this.state == BoatPhysicsController.State.IDLE) {
         this.npcModeArmed = false;
         if (client != null && client.field_1724 != null) {
            client.field_1724.method_7353(class_2561.method_43470("§e[QUANTUM] NPC LINK CANCELLED"), true);
         }
      } else if (this.state != BoatPhysicsController.State.IDLE) {
         this.manuallyStoppedInThisBoat = true;
         this.stop(client, "§c[Speedboat] Autopilot OFF");
      } else if (client != null && client.field_1724 != null && client.field_1687 != null) {
         if (client.field_1724.method_5854() instanceof class_10255 boat) {
            this.manuallyStoppedInThisBoat = false;
            this.engageFromBoat(client, boat, true);
         } else {
            client.field_1724.method_7353(class_2561.method_43470("§e[Speedboat] Sit in a boat, look down the track, and press G!"), true);
         }
      }
   }

   private void engageFromBoat(class_310 client, class_10255 boat, boolean manualPressG) {
      class_638 world = client.field_1687;
      class_746 player = client.field_1724;
      if (world != null && player != null) {
         float boatYaw = boat.method_36454();
         float playerYaw = player.method_36454();
         double boatDirX = -Math.sin(Math.toRadians((double)boatYaw));
         double boatDirZ = Math.cos(Math.toRadians((double)boatYaw));
         double playerDirX = -Math.sin(Math.toRadians((double)playerYaw));
         double playerDirZ = Math.cos(Math.toRadians((double)playerYaw));
         boolean barrierInFrontOfBoat = this.scanner.hasBarrierBlocksAhead(world, boat, boatDirX, boatDirZ);
         boolean barrierInFrontOfPlayer = this.scanner.hasBarrierBlocksAhead(world, boat, playerDirX, playerDirZ);
         boolean hasGate;
         if (manualPressG) {
            this.savedStartDirX = playerDirX;
            this.savedStartDirZ = playerDirZ;
            hasGate = barrierInFrontOfPlayer;
         } else if (barrierInFrontOfBoat) {
            this.savedStartDirX = boatDirX;
            this.savedStartDirZ = boatDirZ;
            hasGate = true;
         } else if (barrierInFrontOfPlayer) {
            this.savedStartDirX = playerDirX;
            this.savedStartDirZ = playerDirZ;
            hasGate = true;
         } else {
            double[] probed = this.scanner.probeCorridorDirection(world, boat.method_19538(), boatYaw, this.config, false);
            this.savedStartDirX = probed[0];
            this.savedStartDirZ = probed[1];
            hasGate = false;
         }

         this.forwardDirX = this.savedStartDirX;
         this.forwardDirZ = this.savedStartDirZ;
         double savedYawDeg = Math.toDegrees(Math.atan2(-this.savedStartDirX, this.savedStartDirZ));
         this.resetControlMemory(boat, savedYawDeg);
         if (hasGate) {
            this.state = BoatPhysicsController.State.WAITING_GATE;
            this.activeMechanic = "BARRIER WAIT";
            this.releaseAllKeys(client);
            this.rescanTrack(world, boat, false, true);
            player.method_7353(class_2561.method_43470("§e[Speedboat] Direction SAVED — Waiting for barrier blocks to clear..."), true);
         } else {
            this.state = BoatPhysicsController.State.RACING;
            this.activeMechanic = "LOCKED DIR";
            this.rescanTrack(world, boat, true, false);
            player.method_7353(class_2561.method_43470("§b[Speedboat v4] Direction SAVED — Racing active!"), true);
         }
      }
   }

   private void resetControlMemory(class_10255 boat, double initYaw) {
      this.lastBoatPos = boat.method_19538();
      this.lastVelocity = boat.method_18798();
      this.estimatedAcceleration = class_243.field_1353;
      this.boostWindow = false;
      this.boostTicksSinceLast = 0;
      this.boostPulseTicks = 0;
      this.lastBoatEntityId = boat.method_5628();
      this.lastScanPos = null;
      this.ticksSinceScan = 99;
      this.lastBoatYaw = boat.method_36454();
      this.measuredOmega = 0.0;
      this.hasYawSample = true;
      this.smoothedTargetYaw = initYaw;
      this.hasTargetYaw = true;
      this.yawIntegral = 0.0;
      this.lastSteerCmd = 0;
      this.ticksSinceSteerChange = 10;
      this.pureWSettleTicks = 0;
      this.lockedPassSide = 0.0;
      this.passLockTimer = 0;
      this.smoothedAvoidOffset = 0.0;
      this.stuckTicks = 0;
      this.recoveryTicks = 0;
      this.recoveryCooldown = 20;
      this.teleportSettleTicks = 0;
   }

   public void stop(class_310 client, String message) {
      this.state = BoatPhysicsController.State.IDLE;
      this.npcModeArmed = false;
      this.activeMechanic = "STANDBY";
      this.activeTargetPoint = null;
      this.boostWindow = false;
      this.avoidedObstacles = List.of();
      this.yawIntegral = 0.0;
      this.lastSteerCmd = 0;
      this.hasTargetYaw = false;
      this.lastBoatPos = null;
      this.releaseAllKeys(client);
      if (message != null && client != null && client.field_1724 != null) {
         client.field_1724.method_7353(class_2561.method_43470(message), true);
      }
   }

   private void releaseAllKeys(class_310 client) {
      this.outW = this.outA = this.outS = this.outD = false;
      if (client != null && client.field_1690 != null) {
         if (this.boostPulseTicks > 0) {
            this.boostPulseTicks = 0;
            client.field_1690.field_1832.method_23481(this.isPhysicalShiftDown(client));
         }

         client.field_1690.field_1894.method_23481(false);
         client.field_1690.field_1881.method_23481(false);
         client.field_1690.field_1913.method_23481(false);
         client.field_1690.field_1849.method_23481(false);
      }
   }

   public void tick(class_310 client) {
      try {
         this.tickSafe(client);
      } catch (Exception var3) {
         SpeedboatAutoMod.LOGGER.warn("Speedboat tick recovered from error: {}", var3.getMessage());
         this.currentPath = List.of();
         this.lastScanPos = null;
         this.ticksSinceScan = 99;
         this.yawIntegral = 0.0;
         this.lastSteerCmd = 0;
      }
   }

   private void tickSafe(class_310 client) {
      if (client != null && client.field_1724 != null && client.field_1687 != null) {
         class_746 player = client.field_1724;
         class_638 world = client.field_1687;
         if (this.boostPulseTicks > 0 && client.field_1690 != null) {
            this.boostPulseTicks = 0;
            client.field_1690.field_1832.method_23481(this.isPhysicalShiftDown(client));
         }

         class_243 playerPos = player.method_19538();
         boolean farTeleported = false;
         if (this.lastPlayerPos != null && Double.isFinite(playerPos.field_1352) && Double.isFinite(this.lastPlayerPos.field_1352)) {
            double jumpDist = playerPos.method_1022(this.lastPlayerPos);
            if (jumpDist > 100.0) {
               farTeleported = true;
               if (this.state != BoatPhysicsController.State.IDLE) {
                  this.manuallyStoppedInThisBoat = true;
                  this.stop(client, "§e[Speedboat] Teleported >100 blocks — Autopilot OFF");
               }
            }
         }

         this.lastPlayerPos = playerPos;
         boolean sneakNow = client.field_1690 != null && client.field_1690.field_1832.method_1434();
         boolean inBoat = player.method_5854() instanceof class_10255;
         if (!inBoat) {
            if (this.wasInBoat) {
               if (!sneakNow && !this.playerPressedSneakLastTick) {
                  if (this.state != BoatPhysicsController.State.IDLE) {
                     this.releaseAllKeys(client);
                     this.state = BoatPhysicsController.State.WAITING_BOAT;
                     this.activeMechanic = "WAIT BOAT";
                  }
               } else if (this.state != BoatPhysicsController.State.IDLE) {
                  this.stop(client, "§e[Speedboat] Dismounted — Autopilot OFF");
               }
            }

            this.wasInBoat = false;
            this.manuallyStoppedInThisBoat = false;
            this.lastBoatEntityId = -1;
            this.lastBoatPos = null;
            this.playerPressedSneakLastTick = sneakNow;
            if (this.state == BoatPhysicsController.State.IDLE) {
               this.currentPath = List.of();
            }
         } else {
            class_10255 boat = (class_10255)player.method_5854();
            class_243 boatPos = boat.method_19538();
            class_243 vel = boat.method_18798();
            if (Double.isFinite(vel.field_1352) && Double.isFinite(vel.field_1350) && Double.isFinite(boatPos.field_1352)) {
               boolean justEnteredBoat = !this.wasInBoat;
               boolean swappedBoatEntity = this.wasInBoat && this.lastBoatEntityId != -1 && boat.method_5628() != this.lastBoatEntityId;
               this.wasInBoat = true;
               this.playerPressedSneakLastTick = sneakNow;
               this.updateAcceleration(vel);
               double speedBpt = Math.hypot(vel.field_1352, vel.field_1350);
               this.currentSpeedBps = speedBpt * 20.0;
               float boatYaw = boat.method_36454();
               if (justEnteredBoat) {
                  if (this.npcModeArmed && this.state == BoatPhysicsController.State.IDLE) {
                     this.npcModeArmed = false;
                     this.engageFromBoat(client, boat, false);
                     player.method_7353(class_2561.method_43470("§b[QUANTUM] NPC START CONFIRMED"), true);
                  } else if (this.state == BoatPhysicsController.State.WAITING_BOAT) {
                     this.engageFromBoat(client, boat, false);
                  } else if (this.state == BoatPhysicsController.State.IDLE && this.config.autoStartOnBoat && !this.manuallyStoppedInThisBoat && !farTeleported
                     )
                   {
                     this.engageFromBoat(client, boat, false);
                  } else if (farTeleported && this.config.autoStartOnBoat) {
                     double bdx = -Math.sin(Math.toRadians((double)boatYaw));
                     double bdz = Math.cos(Math.toRadians((double)boatYaw));
                     if (this.scanner.hasBarrierBlocksAhead(world, boat, bdx, bdz)) {
                        this.manuallyStoppedInThisBoat = false;
                        this.engageFromBoat(client, boat, false);
                     }
                  }
               }

               boolean shortTeleported = false;
               if (!justEnteredBoat && this.lastBoatPos != null) {
                  double jumpHoriz = Math.hypot(boatPos.field_1352 - this.lastBoatPos.field_1352, boatPos.field_1350 - this.lastBoatPos.field_1350);
                  double jumpVert = Math.abs(boatPos.field_1351 - this.lastBoatPos.field_1351);
                  double jump3d = boatPos.method_1022(this.lastBoatPos);
                  if (jump3d > 100.0) {
                     if (this.state != BoatPhysicsController.State.IDLE) {
                        this.manuallyStoppedInThisBoat = true;
                        this.stop(client, "§e[Speedboat] Teleported >100 blocks — Autopilot OFF");
                     }
                  } else if (jumpHoriz > 5.5 || jumpVert > 2.2 || swappedBoatEntity) {
                     shortTeleported = true;
                  }
               }

               if (shortTeleported && this.state != BoatPhysicsController.State.IDLE) {
                  this.handleShortTeleport(client, boat);
               } else if (this.hasYawSample) {
                  double rawOmega = (double)class_3532.method_15393(boatYaw - this.lastBoatYaw);
                  this.measuredOmega = class_3532.method_15350(rawOmega, -16.0, 16.0);
               } else {
                  this.measuredOmega = 0.0;
                  this.hasYawSample = true;
               }

               this.lastBoatYaw = boatYaw;
               this.lastBoatPos = boatPos;
               this.lastBoatEntityId = boat.method_5628();
               if (speedBpt > 0.03) {
                  double velYaw = Math.toDegrees(Math.atan2(-vel.field_1352, vel.field_1350));
                  this.currentSlipDeg = class_3532.method_15338((double)boatYaw - velYaw);
               } else {
                  this.currentSlipDeg = 0.0;
               }

               if (this.state == BoatPhysicsController.State.IDLE) {
                  if (this.config.renderRacingLine && this.tickCounter++ % 8 == 0) {
                     double rad = Math.toRadians((double)player.method_36454());
                     this.forwardDirX = -Math.sin(rad);
                     this.forwardDirZ = Math.cos(rad);
                     this.rescanTrack(world, boat, false, false);
                  }
               } else if (this.physicalDrivingInput(client)) {
                  this.npcModeArmed = false;
                  this.manuallyStoppedInThisBoat = true;
                  this.stop(client, "§e[QUANTUM] MANUAL TAKEOVER — PRESS G OR RIGHT-CLICK AN NPC TO RESTART");
               } else if (client.field_1755 != null) {
                  this.releaseAllKeys(client);
                  this.activeMechanic = "GUI PAUSED";
               } else {
                  this.tickCounter++;
                  this.ticksSinceScan++;
                  this.ticksSinceSteerChange++;
                  if (this.recoveryCooldown > 0) {
                     this.recoveryCooldown--;
                  }

                  if (this.pureWSettleTicks > 0) {
                     this.pureWSettleTicks--;
                  }

                  if (this.passLockTimer > 0) {
                     this.passLockTimer--;
                     if (this.passLockTimer == 0) {
                        this.lockedPassSide = 0.0;
                     }
                  }

                  if (this.state == BoatPhysicsController.State.WAITING_GATE) {
                     this.forwardDirX = this.savedStartDirX;
                     this.forwardDirZ = this.savedStartDirZ;
                     boolean stillBlocked = this.scanner.hasBarrierBlocksAhead(world, boat, this.savedStartDirX, this.savedStartDirZ);
                     if (stillBlocked) {
                        this.releaseAllKeys(client);
                        this.activeMechanic = "BARRIER WAIT";
                        if (this.ticksSinceScan >= 6 || this.currentPath.size() < 4) {
                           this.rescanTrack(world, boat, false, true);
                        }

                        return;
                     }

                     double savedYaw = Math.toDegrees(Math.atan2(-this.savedStartDirX, this.savedStartDirZ));
                     this.forwardDirX = this.savedStartDirX;
                     this.forwardDirZ = this.savedStartDirZ;
                     this.smoothedTargetYaw = savedYaw;
                     this.hasTargetYaw = true;
                     this.yawIntegral = 0.0;
                     this.lastSteerCmd = 0;
                     this.stuckTicks = 0;
                     this.recoveryCooldown = 25;
                     this.state = BoatPhysicsController.State.RACING;
                     this.activeMechanic = "GO! LAUNCH";
                     this.rescanTrack(world, boat, true, false);
                     player.method_7353(class_2561.method_43470("§a[Speedboat] Barriers cleared — GO!"), true);
                  }

                  if (this.teleportSettleTicks > 0) {
                     this.teleportSettleTicks--;
                     this.activeMechanic = "SERVER RESYNC";
                     this.rescanTrack(world, boat, true, false);
                     this.releaseAllKeys(client);
                  } else {
                     boolean needRescan = this.currentPath.size() < 6 || this.ticksSinceScan >= 10;
                     if (!needRescan && this.lastScanPos != null) {
                        double moved = Math.hypot(boatPos.field_1352 - this.lastScanPos.field_1352, boatPos.field_1350 - this.lastScanPos.field_1350);
                        if (moved >= 5.0) {
                           needRescan = true;
                        }
                     }

                     if (needRescan) {
                        this.rescanTrack(world, boat, this.state == BoatPhysicsController.State.RACING, false);
                     }

                     float slipperiness = this.getSurfaceSlipperiness(world, boat);
                     if (this.state == BoatPhysicsController.State.RACING && this.recoveryCooldown == 0) {
                        this.detectCrashOrStall(world, boat);
                     }

                     if (this.state == BoatPhysicsController.State.RECOVERY) {
                        this.runRecoveryControl(boat, slipperiness);
                     } else {
                        this.runRacingControl(client, boat, vel, speedBpt, slipperiness);
                     }

                     this.applyMovementKeys(client);
                     this.tryAutoBoost(client, boat);
                     this.lastSpeedBps = this.currentSpeedBps;
                  }
               }
            }
         }
      } else {
         if (this.state != BoatPhysicsController.State.IDLE) {
            this.stop(client, null);
         }

         this.lastPlayerPos = null;
         this.wasInBoat = false;
      }
   }

   private void handleShortTeleport(class_310 client, class_10255 boat) {
      class_638 world = client.field_1687;
      class_746 player = client.field_1724;
      if (world != null && player != null) {
         this.currentPath = List.of();
         this.avoidedObstacles = List.of();
         float refYaw = (double)Math.abs(class_3532.method_15393(boat.method_36454() - this.lastBoatYaw)) > 15.0
            ? boat.method_36454()
            : (float)Math.toDegrees(Math.atan2(-this.forwardDirX, this.forwardDirZ));
         double refDirX = -Math.sin(Math.toRadians((double)refYaw));
         double refDirZ = Math.cos(Math.toRadians((double)refYaw));
         if (this.scanner.hasBarrierBlocksAhead(world, boat, refDirX, refDirZ)) {
            this.savedStartDirX = refDirX;
            this.savedStartDirZ = refDirZ;
            this.forwardDirX = refDirX;
            this.forwardDirZ = refDirZ;
            this.resetControlMemory(boat, (double)refYaw);
            this.state = BoatPhysicsController.State.WAITING_GATE;
            this.activeMechanic = "BARRIER WAIT";
            this.releaseAllKeys(client);
            this.rescanTrack(world, boat, false, true);
         } else {
            double[] probed = this.scanner.probeCorridorDirection(world, boat.method_19538(), refYaw, this.config, false);
            this.forwardDirX = probed[0];
            this.forwardDirZ = probed[1];
            this.resetControlMemory(boat, Math.toDegrees(Math.atan2(-this.forwardDirX, this.forwardDirZ)));
            this.state = BoatPhysicsController.State.RACING;
            this.teleportSettleTicks = 2;
            this.activeMechanic = "TELEPORT SYNC";
            this.rescanTrack(world, boat, true, false);
         }
      }
   }

   private void rescanTrack(class_638 world, class_10255 boat, boolean allowHeadingAdvance, boolean ignoreStartGateBarriers) {
      this.ticksSinceScan = 0;
      class_243 boatPos = boat.method_19538();
      List<TrackSlice> slices = this.scanner.scanAhead(world, boatPos, this.forwardDirX, this.forwardDirZ, this.config, ignoreStartGateBarriers);
      if (slices.size() < 3 && this.state == BoatPhysicsController.State.RACING) {
         float curForwardYaw = (float)Math.toDegrees(Math.atan2(-this.forwardDirX, this.forwardDirZ));
         double[] probed = this.scanner.probeCorridorDirection(world, boatPos, curForwardYaw, this.config, false);
         slices = this.scanner.scanAhead(world, boatPos, probed[0], probed[1], this.config, false);
         if (slices.size() >= 3 && probed[0] * this.forwardDirX + probed[1] * this.forwardDirZ > 0.25) {
            this.forwardDirX = probed[0];
            this.forwardDirZ = probed[1];
         }
      }

      if (slices.size() >= 3) {
         this.currentPath = RacingLineOptimizer.optimize(slices, boatPos, this.config);
         this.lastScanPos = boatPos;
         if (allowHeadingAdvance && this.currentPath.size() >= 5) {
            int lookIdx = Math.min(4, this.currentPath.size() - 1);
            RacingLineOptimizer.PathNode n = this.currentPath.get(lookIdx);
            double dot = n.tangentX * this.forwardDirX + n.tangentZ * this.forwardDirZ;
            if (dot > 0.25) {
               double nx = this.forwardDirX * 0.65 + n.tangentX * 0.35;
               double nz = this.forwardDirZ * 0.65 + n.tangentZ * 0.35;
               double len = Math.hypot(nx, nz);
               if (len > 1.0E-4) {
                  this.forwardDirX = nx / len;
                  this.forwardDirZ = nz / len;
               }
            }
         }
      }
   }

   private void detectCrashOrStall(class_638 world, class_10255 boat) {
      boolean nearbyEnemyBump = this.isEnemyTouchingBoat(world, boat);
      double boatRad = Math.toRadians((double)boat.method_36454());
      double noseX = -Math.sin(boatRad);
      double noseZ = Math.cos(boatRad);
      double facingDot = noseX * this.forwardDirX + noseZ * this.forwardDirZ;
      boolean hardWallCrash = boat.field_5976 && !nearbyEnemyBump && this.lastSpeedBps > 14.0 && this.currentSpeedBps < this.lastSpeedBps * 0.35;
      boolean stalled = this.currentSpeedBps < 1.8 && this.outW;
      boolean spunBackwards = facingDot < -0.6 && this.currentSpeedBps < 8.0;
      if (!stalled && (!boat.field_5976 || nearbyEnemyBump || !(this.currentSpeedBps < 3.0))) {
         this.stuckTicks = Math.max(0, this.stuckTicks - 2);
      } else {
         this.stuckTicks++;
      }

      if (hardWallCrash || this.stuckTicks >= 16 || spunBackwards) {
         this.state = BoatPhysicsController.State.RECOVERY;
         this.recoveryTicks = 0;
         this.recoveryPhase = boat.field_5976 ? 0 : 1;
         this.stuckTicks = 0;
         this.yawIntegral = 0.0;
      }
   }

   private boolean isEnemyTouchingBoat(class_638 world, class_10255 myBoat) {
      for (class_1297 e : world.method_18112()) {
         if (e != myBoat && e.method_5805() && !myBoat.method_5626(e) && (e instanceof class_10255 || e instanceof class_1657) && e.method_5858(myBoat) < 10.24
            )
          {
            return true;
         }
      }

      return false;
   }

   private void runRecoveryControl(class_10255 boat, float slipperiness) {
      this.boostWindow = false;
      this.recoveryTicks++;
      this.activeMechanic = "RECOVERY";
      double desiredYaw = Math.toDegrees(Math.atan2(-this.forwardDirX, this.forwardDirZ));
      if (this.currentPath.size() >= 4) {
         RacingLineOptimizer.PathNode target = this.currentPath.get(Math.min(5, this.currentPath.size() - 1));
         desiredYaw = Math.toDegrees(Math.atan2(-(target.x - boat.method_23317()), target.z - boat.method_23321()));
         this.activeTargetPoint = new class_243(target.x, target.y + 0.25, target.z);
      }

      this.targetYawDeg = desiredYaw;
      this.smoothedTargetYaw = desiredYaw;
      double yawErr = class_3532.method_15338(desiredYaw - (double)boat.method_36454());
      int steer = this.solveDeadbeatPIDSteer((double)boat.method_36454(), this.measuredOmega, desiredYaw, slipperiness, 2.0, false);
      this.outA = steer < 0;
      this.outD = steer > 0;
      if (this.recoveryPhase == 0) {
         this.outW = false;
         this.outS = true;
         if (!boat.field_5976 && this.recoveryTicks >= 4 || this.recoveryTicks >= 8) {
            this.recoveryPhase = 1;
            this.recoveryTicks = 0;
         }
      } else {
         this.outS = false;
         this.outW = Math.abs(yawErr) < 46.0;
         if (Math.abs(yawErr) < 28.0 && !boat.field_5976 || this.recoveryTicks >= 24) {
            this.state = BoatPhysicsController.State.RACING;
            this.recoveryTicks = 0;
            this.stuckTicks = 0;
            this.recoveryCooldown = 24;
            this.yawIntegral = 0.0;
            this.activeMechanic = "RESUMED";
         }
      }
   }

   private void runRacingControl(class_310 client, class_10255 boat, class_243 vel, double speedBpt, float slipperiness) {
      this.boostWindow = false;
      if (this.currentPath.size() < 2) {
         double holdYaw = Math.toDegrees(Math.atan2(-this.forwardDirX, this.forwardDirZ));
         this.targetYawDeg = this.smoothAngle(holdYaw, 0.35);
         int steer = this.solveDeadbeatPIDSteer(
            (double)boat.method_36454(), this.measuredOmega, this.targetYawDeg, slipperiness, this.config.straightDeadband, true
         );
         this.outA = steer < 0;
         this.outD = steer > 0;
         this.outW = this.currentSpeedBps < 22.0;
         this.outS = false;
         this.activeMechanic = "SEEKING ROAD";
      } else {
         class_243 boatPos = boat.method_19538();
         int closestIdx = 0;
         double closestD2 = Double.MAX_VALUE;
         int searchLimit = Math.min(this.currentPath.size(), 18);

         for (int i = 0; i < searchLimit; i++) {
            RacingLineOptimizer.PathNode node = this.currentPath.get(i);
            double d2 = (node.x - boatPos.field_1352) * (node.x - boatPos.field_1352) + (node.z - boatPos.field_1350) * (node.z - boatPos.field_1350);
            if (d2 < closestD2) {
               closestD2 = d2;
               closestIdx = i;
            }
         }

         if (closestD2 > 100.0) {
            this.lastScanPos = null;
            this.ticksSinceScan = 99;
         }

         double lookaheadDist = class_3532.method_15350(6.0 + this.currentSpeedBps * 0.34, 6.0, this.config.maxLookahead);
         int targetIdx = closestIdx;

         for (double accDist = 0.0; targetIdx < this.currentPath.size() - 1 && accDist < lookaheadDist; targetIdx++) {
            RacingLineOptimizer.PathNode a = this.currentPath.get(targetIdx);
            RacingLineOptimizer.PathNode b = this.currentPath.get(targetIdx + 1);
            accDist += Math.hypot(b.x - a.x, b.z - a.z);
         }

         RacingLineOptimizer.PathNode closestNode = this.currentPath.get(closestIdx);
         RacingLineOptimizer.PathNode targetNode = this.currentPath.get(targetIdx);
         boolean overtaking = false;
         double desiredAvoidShift = 0.0;
         if (this.config.playerAvoidance && client.field_1687 != null) {
            desiredAvoidShift = this.computeBestOvertakeShift(client.field_1687, boat, targetNode, vel);
            if (Math.abs(desiredAvoidShift) > 0.25) {
               overtaking = true;
            }
         } else {
            this.avoidedObstacles = List.of();
         }

         this.smoothedAvoidOffset = this.smoothedAvoidOffset * 0.65 + desiredAvoidShift * 0.35;
         if (Math.abs(this.smoothedAvoidOffset) < 0.08 && !overtaking) {
            this.smoothedAvoidOffset = 0.0;
         }

         double tx = targetNode.x + targetNode.rightX * this.smoothedAvoidOffset;
         double tz = targetNode.z + targetNode.rightZ * this.smoothedAvoidOffset;
         this.activeTargetPoint = new class_243(tx, targetNode.y + 0.25, tz);
         double minUpcomingSpeed = Double.POSITIVE_INFINITY;
         double maxUpcomingAbsK = 0.0;
         double signedUpcomingK = 0.0;
         double pathDistance = 0.0;
         int count = 0;
         double decelBps2 = 18.0;

         for (int ix = closestIdx; ix < this.currentPath.size(); ix++) {
            if (ix > closestIdx) {
               RacingLineOptimizer.PathNode p = this.currentPath.get(ix - 1);
               RacingLineOptimizer.PathNode q = this.currentPath.get(ix);
               pathDistance += Math.hypot(q.x - p.x, q.z - p.z);
            }

            RacingLineOptimizer.PathNode node = this.currentPath.get(ix);
            double reachableCap = Math.sqrt(node.targetSpeedBps * node.targetSpeedBps + 2.0 * decelBps2 * pathDistance);
            minUpcomingSpeed = Math.min(minUpcomingSpeed, reachableCap);
            if (pathDistance <= 38.0) {
               double ak = Math.abs(node.curvature);
               maxUpcomingAbsK = Math.max(maxUpcomingAbsK, ak);
               signedUpcomingK += node.curvature;
               count++;
            }
         }

         if (!Double.isFinite(minUpcomingSpeed)) {
            minUpcomingSpeed = targetNode.targetSpeedBps;
         }

         if (count > 0) {
            signedUpcomingK /= (double)count;
         }

         double boatLatFromCenter = (boatPos.field_1352 - closestNode.centerX) * closestNode.rightX
            + (boatPos.field_1350 - closestNode.centerZ) * closestNode.rightZ;
         double clearanceToWall = Math.min(boatLatFromCenter - closestNode.leftSafeOffset, closestNode.rightSafeOffset - boatLatFromCenter);
         boolean isStraightSection = maxUpcomingAbsK < 0.028 && !overtaking && clearanceToWall > 0.35;
         double predictionSeconds = 0.24;
         double predictedX = boatPos.field_1352
            + vel.field_1352 * 20.0 * predictionSeconds
            + 0.5 * this.estimatedAcceleration.field_1352 * predictionSeconds * predictionSeconds;
         double predictedZ = boatPos.field_1350
            + vel.field_1350 * 20.0 * predictionSeconds
            + 0.5 * this.estimatedAcceleration.field_1350 * predictionSeconds * predictionSeconds;
         double toTargetX = tx - predictedX;
         double toTargetZ = tz - predictedZ;
         double dist = Math.hypot(toTargetX, toTargetZ);
         double dirX = dist > 1.0E-4 ? toTargetX / dist : targetNode.tangentX;
         double dirZ = dist > 1.0E-4 ? toTargetZ / dist : targetNode.tangentZ;
         double directYaw = Math.toDegrees(Math.atan2(-dirX, dirZ));
         double rightDirX = -dirZ;
         double vAlong = vel.field_1352 * dirX + vel.field_1350 * dirZ;
         double vLat = vel.field_1352 * rightDirX + vel.field_1350 * dirX;
         double rawTargetYaw = directYaw;
         double slipLeadDeg = 0.0;
         if (this.config.driftLead > 0.01 && this.currentSpeedBps > 8.0 && (!isStraightSection || Math.abs(vLat) > 0.14)) {
            double slipAngleDeg = Math.toDegrees(Math.atan2(vLat, Math.max(vAlong, 0.35)));
            double maxLead = maxUpcomingAbsK > 0.075 ? 54.0 : 30.0;
            slipLeadDeg = class_3532.method_15350(-slipAngleDeg * 0.74 * this.config.driftLead, -maxLead, maxLead);
            double apexPreRotate = class_3532.method_15350(signedUpcomingK * 115.0 * this.config.driftLead, -20.0, 20.0);
            double totalOffset = class_3532.method_15350(slipLeadDeg + apexPreRotate, -maxLead, maxLead);
            rawTargetYaw = class_3532.method_15338(directYaw + totalOffset);
         }

         double lateralAccel = this.estimatedAcceleration.field_1352 * rightDirX + this.estimatedAcceleration.field_1350 * dirX;
         double lateralDriftForecast = vLat * 20.0 * 0.32 + 0.5 * lateralAccel * 0.32 * 0.32;
         lateralDriftForecast = class_3532.method_15350(lateralDriftForecast, -2.8, 2.8);
         double accelCounterYaw = Math.toDegrees(Math.atan2(lateralDriftForecast * 0.9, Math.max(8.0, lookaheadDist)));
         rawTargetYaw = class_3532.method_15338(rawTargetYaw - accelCounterYaw);
         double smoothAlpha = isStraightSection ? 0.3 : 0.55;
         this.targetYawDeg = this.smoothAngle(rawTargetYaw, smoothAlpha);
         double activeDeadband = isStraightSection ? this.config.straightDeadband : Math.min(1.4, this.config.straightDeadband * 0.5);
         int steer = this.solveDeadbeatPIDSteer(
            (double)boat.method_36454(), this.measuredOmega, this.targetYawDeg, slipperiness, activeDeadband, isStraightSection
         );
         this.outA = steer < 0;
         this.outD = steer > 0;
         double noseToDirectErr = Math.abs(class_3532.method_15338(directYaw - (double)boat.method_36454()));
         boolean extremeHairpinOverspeed = this.currentSpeedBps > minUpcomingSpeed + 16.0 && maxUpcomingAbsK > 0.13;
         if (extremeHairpinOverspeed && noseToDirectErr > 38.0) {
            this.outW = false;
            this.outS = true;
            this.activeMechanic = "S-TAP APEX";
         } else if (noseToDirectErr > 76.0 && this.currentSpeedBps > 11.0) {
            this.outW = false;
            this.outS = false;
            this.activeMechanic = "COAST TURN";
         } else {
            double speedError = minUpcomingSpeed - this.currentSpeedBps;
            this.outW = speedError > -5.0;
            this.outS = speedError < -13.0 && maxUpcomingAbsK > 0.055;
            if (this.outS) {
               this.outW = false;
            }

            this.boostWindow = isStraightSection && !overtaking && !boat.field_5976 && noseToDirectErr < 7.5 && speedError > 5.0 && this.currentSpeedBps > 6.0;
            if (overtaking) {
               this.activeMechanic = "OVERTAKE";
            } else if (steer == 0 && isStraightSection) {
               this.activeMechanic = "PURE W";
            } else if (Math.abs(slipLeadDeg) > 13.0) {
               this.activeMechanic = "DRIFT APEX";
            } else if (steer > 0) {
               this.activeMechanic = "D-TAP";
            } else if (steer < 0) {
               this.activeMechanic = "A-TAP";
            } else {
               this.activeMechanic = "COAST LOCK";
            }
         }
      }
   }

   private int solveDeadbeatPIDSteer(double currentYaw, double currentOmega, double targetYaw, float slipperiness, double deadband, boolean isStraight) {
      double decay = class_3532.method_15350((double)slipperiness, 0.55, 0.992);
      double error = class_3532.method_15338(targetYaw - currentYaw);
      double absErr = Math.abs(error);
      double omegaPred = currentOmega * decay;
      double absOmegaPred = Math.abs(omegaPred);
      if (absErr <= deadband) {
         this.yawIntegral *= 0.25;
         if (absOmegaPred <= 0.42) {
            if (this.lastSteerCmd != 0) {
               this.ticksSinceSteerChange = 0;
               this.pureWSettleTicks = isStraight ? 4 : 1;
            }

            this.lastSteerCmd = 0;
            return 0;
         } else if (absOmegaPred >= 0.58) {
            int freezeCmd = omegaPred > 0.0 ? -1 : 1;
            if (freezeCmd != this.lastSteerCmd) {
               this.ticksSinceSteerChange = 0;
            }

            this.lastSteerCmd = freezeCmd;
            return freezeCmd;
         } else {
            this.lastSteerCmd = 0;
            return 0;
         }
      } else if (this.pureWSettleTicks > 0 && isStraight && absErr < deadband + 1.5 && absOmegaPred < 0.55) {
         return 0;
      } else {
         if (isStraight || error * this.yawIntegral < 0.0) {
            this.yawIntegral *= 0.3;
         } else if (absErr < 28.0) {
            this.yawIntegral = class_3532.method_15350(this.yawIntegral + error * 0.04, -6.0, 6.0);
         }

         double kp = 0.4 * this.config.pidP;
         double ki = 0.06 * this.config.pidP;
         double brakeAccel = class_3532.method_15350(0.76 / this.config.pidD, 0.36, 0.92);
         double maxOmega = 11.0;
         double linearDemand = kp * error + ki * this.yawIntegral;
         double sqrtCeiling = Math.sqrt(2.0 * brakeAccel * Math.max(0.0, absErr - deadband * 0.35));
         double desiredMag = Math.min(Math.min(Math.abs(linearDemand), sqrtCeiling), maxOmega);
         double omegaRef = Math.copySign(desiredMag, linearDemand);
         double deltaOmega = omegaRef - omegaPred;
         double onThresh = isStraight ? 0.72 : 0.62;
         double holdThresh = isStraight ? 0.48 : 0.42;
         int cmd = 0;
         if (this.lastSteerCmd > 0) {
            if (deltaOmega > holdThresh) {
               cmd = 1;
            } else if (deltaOmega < -onThresh) {
               cmd = -1;
            }
         } else if (this.lastSteerCmd < 0) {
            if (deltaOmega < -holdThresh) {
               cmd = -1;
            } else if (deltaOmega > onThresh) {
               cmd = 1;
            }
         } else if (deltaOmega > onThresh) {
            cmd = 1;
         } else if (deltaOmega < -onThresh) {
            cmd = -1;
         }

         if (cmd != 0 && this.lastSteerCmd != 0 && cmd == -this.lastSteerCmd && this.ticksSinceSteerChange <= 2) {
            boolean realCounterBrake = omegaPred * (double)cmd < 0.0 && absOmegaPred >= 0.78;
            if (!realCounterBrake && absErr < 7.5) {
               cmd = 0;
            }
         }

         if (cmd != this.lastSteerCmd) {
            this.ticksSinceSteerChange = 0;
            this.lastSteerCmd = cmd;
         }

         return cmd;
      }
   }

   private double computeBestOvertakeShift(class_638 world, class_10255 myBoat, RacingLineOptimizer.PathNode targetNode, class_243 myVel) {
      List<double[]> predictedEnemyLats = new ArrayList<>();
      List<class_243> threatVisuals = new ArrayList<>();
      double myFwdSpeed = Math.max(0.25, myVel.field_1352 * targetNode.tangentX + myVel.field_1350 * targetNode.tangentZ);
      boolean blockingMyLine = false;

      for (class_1297 entity : world.method_18112()) {
         if (entity != myBoat
            && entity.method_5805()
            && !myBoat.method_5626(entity)
            && (entity instanceof class_10255 || entity instanceof class_1657)
            && !(Math.abs(entity.method_23318() - myBoat.method_23318()) > 2.5)) {
            double dx = entity.method_23317() - myBoat.method_23317();
            double dz = entity.method_23321() - myBoat.method_23321();
            double dist = Math.hypot(dx, dz);
            if (!(dist > 28.0) && !(dist < 0.25)) {
               double fwdDist = dx * targetNode.tangentX + dz * targetNode.tangentZ;
               if (!(fwdDist < -2.2) && !(fwdDist > 25.0)) {
                  class_243 eVel = entity.method_18798();
                  double enemyFwdSpeed = eVel.field_1352 * targetNode.tangentX + eVel.field_1350 * targetNode.tangentZ;
                  double closingSpeed = Math.max(0.22, myFwdSpeed - enemyFwdSpeed);
                  double ttcTicks = class_3532.method_15350(Math.max(0.0, fwdDist) / closingSpeed, 0.0, 16.0);
                  double predX = entity.method_23317() + eVel.field_1352 * ttcTicks;
                  double predZ = entity.method_23321() + eVel.field_1350 * ttcTicks;
                  double enemyLatCenter = (predX - targetNode.centerX) * targetNode.rightX + (predZ - targetNode.centerZ) * targetNode.rightZ;
                  double distToRacingLine = Math.abs(enemyLatCenter - targetNode.lineOffset);
                  if (distToRacingLine < 2.6 || dist < 4.5) {
                     double urgency = class_3532.method_15350((26.0 - Math.max(0.0, fwdDist)) / 26.0, 0.2, 1.0);
                     predictedEnemyLats.add(new double[]{enemyLatCenter, urgency});
                     threatVisuals.add(new class_243(predX, myBoat.method_23318() + 0.55, predZ));
                     if (distToRacingLine < 2.3 || Math.abs(fwdDist) < 3.0 && dist < 3.2) {
                        blockingMyLine = true;
                     }
                  }
               }
            }
         }
      }

      this.avoidedObstacles = threatVisuals;
      if (blockingMyLine && !predictedEnemyLats.isEmpty()) {
         double minSafe = targetNode.leftSafeOffset;
         double maxSafe = targetNode.rightSafeOffset;
         if (maxSafe - minSafe < 0.4) {
            return 0.0;
         } else {
            double bestLat = targetNode.lineOffset;
            double bestScore = -1.0E9;

            for (double candLat = minSafe; candLat <= maxSafe + 0.001; candLat += 0.35) {
               double clampedLat = class_3532.method_15350(candLat, minSafe, maxSafe);
               double minClearance = 99.0;
               double threatPenalty = 0.0;

               for (double[] enemy : predictedEnemyLats) {
                  double sep = Math.abs(clampedLat - enemy[0]);
                  if (sep < minClearance) {
                     minClearance = sep;
                  }

                  if (sep < 2.35) {
                     double overlap = 2.35 - sep;
                     threatPenalty += overlap * overlap * 6.0 * enemy[1];
                  }
               }

               double clearanceReward = Math.min(minClearance, 3.0) * 2.2;
               double lineCost = Math.abs(clampedLat - targetNode.lineOffset) * 0.42;
               double shiftFromLine = clampedLat - targetNode.lineOffset;
               double sideBonus = this.lockedPassSide != 0.0 && shiftFromLine * this.lockedPassSide > 0.2 ? 1.1 : 0.0;
               double score = clearanceReward - threatPenalty - lineCost + sideBonus;
               if (score > bestScore) {
                  bestScore = score;
                  bestLat = clampedLat;
               }
            }

            double shift = bestLat - targetNode.lineOffset;
            if (Math.abs(shift) > 0.35) {
               this.lockedPassSide = Math.signum(shift);
               this.passLockTimer = 16;
            }

            return shift;
         }
      } else {
         return 0.0;
      }
   }

   private double smoothAngle(double rawAngle, double alpha) {
      if (!this.hasTargetYaw) {
         this.smoothedTargetYaw = rawAngle;
         this.hasTargetYaw = true;
         return rawAngle;
      } else {
         double diff = class_3532.method_15338(rawAngle - this.smoothedTargetYaw);
         this.smoothedTargetYaw = class_3532.method_15338(this.smoothedTargetYaw + diff * alpha);
         return this.smoothedTargetYaw;
      }
   }

   private float getSurfaceSlipperiness(class_638 world, class_10255 boat) {
      class_2338 pos = class_2338.method_49637(boat.method_23317(), boat.method_23318() - 0.15, boat.method_23321());
      if (!world.method_24794(pos)) {
         return 0.98F;
      } else {
         class_2680 state = world.method_8320(pos);
         return state.method_26204().method_9499();
      }
   }

   private void applyMovementKeys(class_310 client) {
      if (client.field_1690 != null) {
         client.field_1690.field_1894.method_23481(this.outW);
         client.field_1690.field_1881.method_23481(this.outS);
         client.field_1690.field_1913.method_23481(this.outA);
         client.field_1690.field_1849.method_23481(this.outD);
      }
   }

   public static enum State {
      IDLE,
      WAITING_GATE,
      WAITING_BOAT,
      RACING,
      RECOVERY;
   }
}
