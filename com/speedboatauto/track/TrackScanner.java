package com.speedboatauto.track;

import com.speedboatauto.config.SpeedboatConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.class_10255;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_243;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_3532;
import net.minecraft.class_638;
import net.minecraft.class_2338.class_2339;
import net.minecraft.class_2350.class_2351;

public class TrackScanner {
   private static final int GRID_RADIUS = 120;
   private static final int GRID_SIZE = 241;
   private static final int TOTAL_CELLS = 58081;
   private static final int[] DX4 = new int[]{1, -1, 0, 0};
   private static final int[] DZ4 = new int[]{0, 0, 1, -1};
   private static final int[] DX8 = new int[]{1, -1, 0, 0, 1, 1, -1, -1};
   private static final int[] DZ8 = new int[]{0, 0, 1, -1, 1, -1, 1, -1};
   private static final double[] STEP_COST8 = new double[]{1.0, 1.0, 1.0, 1.0, 1.41421356, 1.41421356, 1.41421356, 1.41421356};
   private final boolean[] drivable = new boolean[58081];
   private final boolean[] rearBarricade = new boolean[58081];
   private final int[] bfsDist = new int[58081];
   private final int[] wallDist = new int[58081];
   private final int[] queue = new int[58081];
   private final double[] dijkCost = new double[58081];
   private final int[] dijkParent = new int[58081];
   private int[] heapNode = new int[116162];
   private double[] heapKey = new double[116162];
   private int heapSize = 0;
   private boolean gatePortalActive = false;
   private double gateOriginX;
   private double gateOriginZ;
   private double gateFwdX;
   private double gateFwdZ;
   private double gateRightX;
   private double gateRightZ;

   public static boolean isAnyIce(class_2248 block) {
      return block == class_2246.field_10384 || block == class_2246.field_10225 || block == class_2246.field_10295 || block == class_2246.field_10110;
   }

   public boolean hasBarrierBlocksAhead(class_638 world, class_10255 boat, double dirX, double dirZ) {
      if (world != null && boat != null) {
         double len = Math.hypot(dirX, dirZ);
         if (len < 1.0E-4) {
            return false;
         } else {
            dirX /= len;
            dirZ /= len;
            double rightX = -dirZ;
            double rightZ = dirX;
            int baseY = class_3532.method_15357(boat.method_23318() + 0.15);
            class_2339 m = new class_2339();

            for (double d = 0.7; d <= 5.0; d += 0.35) {
               double cx = boat.method_23317() + dirX * d;
               double cz = boat.method_23321() + dirZ * d;

               for (double lat = -0.45; lat <= 0.46; lat += 0.45) {
                  int wx = class_3532.method_15357(cx + rightX * lat);
                  int wz = class_3532.method_15357(cz + rightZ * lat);
                  if (world.method_2935().method_12123(wx >> 4, wz >> 4)) {
                     for (int dy = 0; dy <= 1; dy++) {
                        if (world.method_24794(m.method_10103(wx, baseY + dy, wz)) && world.method_8320(m).method_27852(class_2246.field_10499)) {
                           return true;
                        }
                     }
                  }
               }
            }

            return false;
         }
      } else {
         return false;
      }
   }

   public List<TrackSlice> scanAhead(
      class_638 world, class_243 boatPos, double forwardX, double forwardZ, SpeedboatConfig config, boolean ignoreStartGateBarriers
   ) {
      if (world != null && boatPos != null) {
         int originX = class_3532.method_15357(boatPos.field_1352);
         int originZ = class_3532.method_15357(boatPos.field_1350);
         if (!world.method_2935().method_12123(originX >> 4, originZ >> 4)) {
            return List.of();
         } else {
            double fLen = Math.hypot(forwardX, forwardZ);
            if (fLen < 1.0E-4) {
               forwardX = 0.0;
               forwardZ = 1.0;
            } else {
               forwardX /= fLen;
               forwardZ /= fLen;
            }

            this.gatePortalActive = ignoreStartGateBarriers;
            this.gateOriginX = boatPos.field_1352;
            this.gateOriginZ = boatPos.field_1350;
            this.gateFwdX = forwardX;
            this.gateFwdZ = forwardZ;
            this.gateRightX = -forwardZ;
            this.gateRightZ = forwardX;

            List var14;
            try {
               List<TrackSlice> primary = this.scanInternal(world, boatPos, forwardX, forwardZ, config, -0.75, -4.25, 4);
               if (primary.size() < 3) {
                  return this.scanInternal(world, boatPos, forwardX, forwardZ, config, -2.5, -5.5, 7);
               }

               var14 = primary;
            } finally {
               this.gatePortalActive = false;
            }

            return var14;
         }
      } else {
         return List.of();
      }
   }

   public double[] probeCorridorDirection(class_638 world, class_243 boatPos, float refYawDeg, SpeedboatConfig config, boolean ignoreStartGateBarriers) {
      double baseRad = Math.toRadians((double)refYawDeg);
      double bestX = -Math.sin(baseRad);
      double bestZ = Math.cos(baseRad);
      if (world != null && boatPos != null) {
         int originX = class_3532.method_15357(boatPos.field_1352);
         int originZ = class_3532.method_15357(boatPos.field_1350);
         if (!world.method_2935().method_12123(originX >> 4, originZ >> 4)) {
            return new double[]{bestX, bestZ};
         } else {
            int trackY = this.findFloorY(world, originX, class_3532.method_15357(boatPos.field_1351 - 0.1), originZ);
            class_2339 m = new class_2339();
            boolean wallBounded = config.trackMode != SpeedboatConfig.TrackMode.ICE_ONLY;
            this.gatePortalActive = ignoreStartGateBarriers;
            this.gateOriginX = boatPos.field_1352;
            this.gateOriginZ = boatPos.field_1350;
            this.gateFwdX = bestX;
            this.gateFwdZ = bestZ;
            this.gateRightX = -bestZ;
            this.gateRightZ = bestX;

            try {
               double bestScore = -1.0;

               for (int degOff = -35; degOff <= 35; degOff += 7) {
                  double rad = Math.toRadians((double)(refYawDeg + (float)degOff));
                  double dx = -Math.sin(rad);
                  double dz = Math.cos(rad);
                  double clear = this.measureWallRay(world, m, boatPos.field_1352, trackY, boatPos.field_1350, dx, dz, wallBounded, 36.0);
                  double score = clear - (double)Math.abs(degOff) * 0.1;
                  if (score > bestScore) {
                     bestScore = score;
                     bestX = dx;
                     bestZ = dz;
                  }
               }
            } finally {
               this.gatePortalActive = false;
            }

            return new double[]{bestX, bestZ};
         }
      } else {
         return new double[]{bestX, bestZ};
      }
   }

   private List<TrackSlice> scanInternal(
      class_638 world, class_243 boatPos, double forwardX, double forwardZ, SpeedboatConfig config, double barNear, double barFar, int seedSearchRadius
   ) {
      int originX = class_3532.method_15357(boatPos.field_1352);
      int originZ = class_3532.method_15357(boatPos.field_1350);
      int trackY = this.findFloorY(world, originX, class_3532.method_15357(boatPos.field_1351 - 0.1), originZ);
      double rightX = -forwardZ;
      double rightZ = forwardX;
      class_2339 mutable = new class_2339();

      boolean wallBounded = switch (config.trackMode) {
         case WALLS_ANY_FLOOR -> true;
         case ICE_ONLY -> false;
         case AUTO_WALLS -> this.detectCorridorWalls(world, mutable, boatPos.field_1352, trackY, boatPos.field_1350, forwardX, forwardZ, rightX, forwardX);
      };
      Arrays.fill(this.drivable, false);
      Arrays.fill(this.rearBarricade, false);
      Arrays.fill(this.bfsDist, -1);
      Arrays.fill(this.wallDist, 999);
      double leftSpan = this.measureWallRay(world, mutable, boatPos.field_1352, trackY, boatPos.field_1350, -rightX, -forwardX, wallBounded, 24.0);
      double rightSpan = this.measureWallRay(world, mutable, boatPos.field_1352, trackY, boatPos.field_1350, rightX, forwardX, wallBounded, 24.0);
      int barRadius = Math.min(28, (int)Math.ceil(Math.max(leftSpan, rightSpan) + 5.5));

      for (int dz = -barRadius; dz <= barRadius; dz++) {
         for (int dx = -barRadius; dx <= barRadius; dx++) {
            double relX = (double)(originX + dx) + 0.5 - boatPos.field_1352;
            double relZ = (double)(originZ + dz) + 0.5 - boatPos.field_1350;
            double fwdProj = relX * forwardX + relZ * forwardZ;
            double latProj = relX * rightX + relZ * rightZ;
            if (fwdProj <= barNear && fwdProj >= barFar && latProj >= -(leftSpan + 2.5) && latProj <= rightSpan + 2.5) {
               int gx = 120 + dx;
               int gz = 120 + dz;
               if (inBounds(gx, gz)) {
                  this.rearBarricade[idx(gx, gz)] = true;
               }
            }
         }
      }

      int seedGx = 120;
      int seedGz = 120;
      boolean seedValid = this.checkDrivable(world, mutable, originX, trackY, originZ, wallBounded) && !this.rearBarricade[idx(seedGx, seedGz)];
      if (!seedValid) {
         int bestScore = Integer.MAX_VALUE;

         for (int dz = -seedSearchRadius; dz <= seedSearchRadius; dz++) {
            for (int dxx = -seedSearchRadius; dxx <= seedSearchRadius; dxx++) {
               int gx = 120 + dxx;
               int gz = 120 + dz;
               if (inBounds(gx, gz) && !this.rearBarricade[idx(gx, gz)] && this.checkDrivable(world, mutable, originX + dxx, trackY, originZ + dz, wallBounded)
                  )
                {
                  double fwd = (double)dxx * forwardX + (double)dz * forwardZ;
                  int score = dxx * dxx + dz * dz + (fwd < -0.5 ? 14 : 0);
                  if (score < bestScore) {
                     bestScore = score;
                     seedGx = gx;
                     seedGz = gz;
                     seedValid = true;
                  }
               }
            }
         }
      }

      if (!seedValid) {
         return List.of();
      } else {
         int seedIdx = idx(seedGx, seedGz);
         int maxDepth = Math.min(config.scanDepth, 117);
         int qHead = 0;
         int qTail = 0;
         this.drivable[seedIdx] = true;
         this.bfsDist[seedIdx] = 0;
         this.queue[qTail++] = seedIdx;
         List<Integer> visited = new ArrayList<>(2048);
         visited.add(seedIdx);
         int maxReachedDist = 0;

         while (qHead < qTail) {
            int cIdx = this.queue[qHead++];
            int cx = cIdx % 241;
            int cz = cIdx / 241;
            int cDist = this.bfsDist[cIdx];
            if (cDist > maxReachedDist) {
               maxReachedDist = cDist;
            }

            if (cDist < maxDepth) {
               for (int k = 0; k < 4; k++) {
                  int nx = cx + DX4[k];
                  int nz = cz + DZ4[k];
                  if (inBounds(nx, nz)) {
                     int nIdx = idx(nx, nz);
                     if (this.bfsDist[nIdx] == -1 && !this.rearBarricade[nIdx]) {
                        int wx = originX + (nx - 120);
                        int wz = originZ + (nz - 120);
                        if (this.checkDrivable(world, mutable, wx, trackY, wz, wallBounded)) {
                           this.drivable[nIdx] = true;
                           this.bfsDist[nIdx] = cDist + 1;
                           this.queue[qTail++] = nIdx;
                           visited.add(nIdx);
                        }
                     }
                  }
               }
            }
         }

         if (maxReachedDist >= 4 && visited.size() >= 6) {
            qHead = 0;
            qTail = 0;

            for (int vIdx : visited) {
               int gx = vIdx % 241;
               int gz = vIdx / 241;
               boolean touchesWall = false;

               for (int kx = 0; kx < 8; kx++) {
                  int nx = gx + DX8[kx];
                  int nz = gz + DZ8[kx];
                  int nIdx = idx(nx, nz);
                  if (!this.rearBarricade[nIdx] && !this.drivable[nIdx]) {
                     int wx = originX + (nx - 120);
                     int wz = originZ + (nz - 120);
                     if (!this.checkDrivable(world, mutable, wx, trackY, wz, wallBounded)) {
                        touchesWall = true;
                        break;
                     }
                  }
               }

               if (touchesWall) {
                  this.wallDist[vIdx] = 0;
                  this.queue[qTail++] = vIdx;
               }
            }

            while (qHead < qTail) {
               int cIdxx = this.queue[qHead++];
               int cxx = cIdxx % 241;
               int czx = cIdxx / 241;
               int cDistx = this.wallDist[cIdxx];
               if (cDistx < 16) {
                  for (int kxx = 0; kxx < 4; kxx++) {
                     int nx = cxx + DX4[kxx];
                     int nz = czx + DZ4[kxx];
                     int nIdx = idx(nx, nz);
                     if (this.drivable[nIdx] && this.wallDist[nIdx] > cDistx + 1) {
                        this.wallDist[nIdx] = cDistx + 1;
                        this.queue[qTail++] = nIdx;
                     }
                  }
               }
            }

            int goalIdx = -1;
            double bestGoalScore = -1.0E9;
            int frontierThreshold = Math.max(2, maxReachedDist - 3);

            for (int vIdx : visited) {
               int d = this.bfsDist[vIdx];
               if (d >= frontierThreshold) {
                  int wd = Math.min(this.wallDist[vIdx], 12);
                  double score = (double)d * 2.2 + (double)wd * 1.8;
                  if (score > bestGoalScore) {
                     bestGoalScore = score;
                     goalIdx = vIdx;
                  }
               }
            }

            if (goalIdx >= 0 && goalIdx != seedIdx) {
               for (int vIdxx : visited) {
                  this.dijkCost[vIdxx] = Double.POSITIVE_INFINITY;
                  this.dijkParent[vIdxx] = -1;
               }

               this.heapSize = 0;
               this.dijkCost[seedIdx] = 0.0;
               this.heapPush(seedIdx, 0.0);

               while (this.heapSize > 0) {
                  double cCost = this.heapKey[0];
                  int cIdxx = this.heapPop();
                  if (!(cCost > this.dijkCost[cIdxx])) {
                     if (cIdxx == goalIdx) {
                        break;
                     }

                     int cxx = cIdxx % 241;
                     int czx = cIdxx / 241;

                     for (int kxxx = 0; kxxx < 8; kxxx++) {
                        int nx = cxx + DX8[kxxx];
                        int nz = czx + DZ8[kxxx];
                        int nIdx = idx(nx, nz);
                        if (this.drivable[nIdx] && (kxxx < 4 || this.drivable[idx(cxx + DX8[kxxx], czx)] && this.drivable[idx(cxx, czx + DZ8[kxxx])])) {
                           double clr = (double)Math.min(this.wallDist[nIdx], 12) + 0.75;
                           double penalty = 18.0 / (clr * clr);
                           double nextCost = cCost + STEP_COST8[kxxx] * (1.0 + penalty);
                           if (nextCost < this.dijkCost[nIdx]) {
                              this.dijkCost[nIdx] = nextCost;
                              this.dijkParent[nIdx] = cIdxx;
                              this.heapPush(nIdx, nextCost);
                           }
                        }
                     }
                  }
               }

               if (this.dijkParent[goalIdx] == -1) {
                  return List.of();
               } else {
                  List<double[]> densePath = new ArrayList<>(maxReachedDist + 4);
                  int cur = goalIdx;

                  for (int guard = 0; cur != -1 && guard++ < 58081; cur = this.dijkParent[cur]) {
                     double wx = (double)(originX + (cur % 241 - 120)) + 0.5;
                     double wz = (double)(originZ + (cur / 241 - 120)) + 0.5;
                     densePath.add(new double[]{wx, wz});
                     if (cur == seedIdx) {
                        break;
                     }
                  }

                  int i = 0;

                  for (int j = densePath.size() - 1; i < j; j--) {
                     double[] tmp = densePath.get(i);
                     densePath.set(i, densePath.get(j));
                     densePath.set(j, tmp);
                     i++;
                  }

                  if (densePath.size() < 4) {
                     return List.of();
                  } else {
                     List<double[]> spine = new ArrayList<>();
                     spine.add(densePath.get(0));
                     double acc = 0.0;

                     for (int ix = 1; ix < densePath.size() - 1; ix++) {
                        double[] prev = densePath.get(ix - 1);
                        double[] curr = densePath.get(ix);
                        acc += Math.hypot(curr[0] - prev[0], curr[1] - prev[1]);
                        if (acc >= 2.0) {
                           spine.add(new double[]{curr[0], curr[1]});
                           acc = 0.0;
                        }
                     }

                     spine.add(densePath.get(densePath.size() - 1));
                     if (spine.size() < 3) {
                        return List.of();
                     } else {
                        for (int pass = 0; pass < 3; pass++) {
                           for (int ixx = 1; ixx < spine.size() - 1; ixx++) {
                              double[] prev = spine.get(ixx - 1);
                              double[] curr = spine.get(ixx);
                              double[] next = spine.get(ixx + 1);
                              double sx = curr[0] * 0.5 + (prev[0] + next[0]) * 0.25;
                              double sz = curr[1] * 0.5 + (prev[1] + next[1]) * 0.25;
                              if (this.checkDrivable(world, mutable, class_3532.method_15357(sx), trackY, class_3532.method_15357(sz), wallBounded)) {
                                 curr[0] = sx;
                                 curr[1] = sz;
                              }
                           }
                        }

                        List<TrackSlice> slices = new ArrayList<>(spine.size());
                        double renderY = (double)trackY + 1.0;

                        for (int ixxx = 0; ixxx < spine.size(); ixxx++) {
                           double[] p = spine.get(ixxx);
                           double[] prev = spine.get(Math.max(0, ixxx - 1));
                           double[] next = spine.get(Math.min(spine.size() - 1, ixxx + 1));
                           double tx = next[0] - prev[0];
                           double tz = next[1] - prev[1];
                           double tLen = Math.hypot(tx, tz);
                           if (tLen < 1.0E-4) {
                              tx = forwardX;
                              tz = forwardZ;
                           } else {
                              tx /= tLen;
                              tz /= tLen;
                           }

                           double rx = -tz;
                           double rightW = this.measureWallRay(world, mutable, p[0], trackY, p[1], rx, tx, wallBounded, 22.0);
                           double leftW = this.measureWallRay(world, mutable, p[0], trackY, p[1], -rx, -tx, wallBounded, 22.0);
                           double shift = 0.5 * (rightW - leftW);
                           double midX = p[0] + rx * shift;
                           double midZ = p[1] + tx * shift;
                           double halfW = 0.5 * (rightW + leftW);
                           slices.add(new TrackSlice(midX, renderY, midZ, tx, tz, rx, tx, halfW, halfW));
                        }

                        return slices;
                     }
                  }
               }
            } else {
               return List.of();
            }
         } else {
            return List.of();
         }
      }
   }

   private boolean detectCorridorWalls(
      class_638 world, class_2339 mutable, double x, int trackY, double z, double fwdX, double fwdZ, double rightX, double rightZ
   ) {
      int wallHits = 0;

      for (int ahead = 0; ahead <= 8; ahead += 4) {
         double px = x + fwdX * (double)ahead;
         double pz = z + fwdZ * (double)ahead;
         if (this.hitsSolidWallAlongRay(world, mutable, px, trackY, pz, rightX, rightZ, 18.0)) {
            wallHits++;
         }

         if (this.hitsSolidWallAlongRay(world, mutable, px, trackY, pz, -rightX, -rightZ, 18.0)) {
            wallHits++;
         }
      }

      return wallHits >= 2;
   }

   private boolean hitsSolidWallAlongRay(class_638 world, class_2339 m, double startX, int trackY, double startZ, double dirX, double dirZ, double maxDist) {
      for (double d = 1.0; d <= maxDist; d += 0.75) {
         int wx = class_3532.method_15357(startX + dirX * d);
         int wz = class_3532.method_15357(startZ + dirZ * d);
         if (!world.method_2935().method_12123(wx >> 4, wz >> 4)) {
            return false;
         }

         if (this.isWallBlock(world, m, wx, trackY + 1, wz)) {
            return true;
         }
      }

      return false;
   }

   private double measureWallRay(
      class_638 world, class_2339 m, double startX, int trackY, double startZ, double dirX, double dirZ, boolean wallBounded, double maxDist
   ) {
      double d = 0.0;
      double step = 0.4;

      while (d < maxDist) {
         double probe = d + step;
         int wx = class_3532.method_15357(startX + dirX * probe);
         int wz = class_3532.method_15357(startZ + dirZ * probe);
         if (!this.checkDrivable(world, m, wx, trackY, wz, wallBounded)) {
            return d;
         }

         d = probe;
      }

      return maxDist;
   }

   private int findFloorY(class_638 world, int x, int approxFloorY, int z) {
      class_2339 m = new class_2339();
      int[] offsets = new int[]{0, -1, -2, 1, -3};
      int fallbackY = approxFloorY;
      boolean foundFallback = false;

      for (int dy : offsets) {
         int y = approxFloorY + dy;
         if (world.method_24794(m.method_10103(x, y, z))) {
            class_2680 s = world.method_8320(m);
            if (!s.method_26215() && !s.method_26220(world, m).method_1110() && s.method_26227().method_15769()) {
               if (isAnyIce(s.method_26204())) {
                  return y;
               }

               if (!foundFallback) {
                  fallbackY = y;
                  foundFallback = true;
               }
            }
         }
      }

      return fallbackY;
   }

   private boolean isWallBlock(class_638 world, class_2339 m, int x, int y, int z) {
      if (!world.method_24794(m.method_10103(x, y, z))) {
         return true;
      } else {
         class_2680 s = world.method_8320(m);
         if (!s.method_26227().method_15769()) {
            return true;
         } else {
            if (this.gatePortalActive && s.method_27852(class_2246.field_10499)) {
               double relX = (double)x + 0.5 - this.gateOriginX;
               double relZ = (double)z + 0.5 - this.gateOriginZ;
               double fwd = relX * this.gateFwdX + relZ * this.gateFwdZ;
               double lat = Math.abs(relX * this.gateRightX + relZ * this.gateRightZ);
               if (fwd >= 0.35 && fwd <= 5.5 && lat <= 2.2) {
                  return false;
               }
            }

            class_265 shape = s.method_26220(world, m);
            return !shape.method_1110() && shape.method_1105(class_2351.field_11052) > 0.25;
         }
      }
   }

   private boolean checkDrivable(class_638 world, class_2339 m, int x, int trackY, int z, boolean wallBounded) {
      if (!world.method_2935().method_12123(x >> 4, z >> 4)) {
         return false;
      } else if (!world.method_24794(m.method_10103(x, trackY, z))) {
         return false;
      } else {
         class_2680 floor = world.method_8320(m);
         if (!floor.method_26215() && floor.method_26227().method_15769()) {
            class_265 floorShape = floor.method_26220(world, m);
            if (!floorShape.method_1110() && !(floorShape.method_1105(class_2351.field_11052) < 0.45)) {
               class_2248 b = floor.method_26204();
               if (b == class_2246.field_10092 || b == class_2246.field_10029 || b == class_2246.field_10114 || b == class_2246.field_21211) {
                  return false;
               } else if (!wallBounded && !isAnyIce(b)) {
                  return false;
               } else {
                  return this.isWallBlock(world, m, x, trackY + 1, z) ? false : !this.isWallBlock(world, m, x, trackY + 2, z);
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   private void heapPush(int node, double key) {
      if (this.heapSize >= this.heapNode.length) {
         int newCap = this.heapNode.length * 2;
         this.heapNode = Arrays.copyOf(this.heapNode, newCap);
         this.heapKey = Arrays.copyOf(this.heapKey, newCap);
      }

      int i = this.heapSize++;

      while (i > 0) {
         int parent = i - 1 >>> 1;
         if (this.heapKey[parent] <= key) {
            break;
         }

         this.heapNode[i] = this.heapNode[parent];
         this.heapKey[i] = this.heapKey[parent];
         i = parent;
      }

      this.heapNode[i] = node;
      this.heapKey[i] = key;
   }

   private int heapPop() {
      int result = this.heapNode[0];
      int lastNode = this.heapNode[--this.heapSize];
      double lastKey = this.heapKey[this.heapSize];
      int i = 0;
      int half = this.heapSize >>> 1;

      while (i < half) {
         int child = (i << 1) + 1;
         int right = child + 1;
         if (right < this.heapSize && this.heapKey[right] < this.heapKey[child]) {
            child = right;
         }

         if (lastKey <= this.heapKey[child]) {
            break;
         }

         this.heapNode[i] = this.heapNode[child];
         this.heapKey[i] = this.heapKey[child];
         i = child;
      }

      if (this.heapSize > 0) {
         this.heapNode[i] = lastNode;
         this.heapKey[i] = lastKey;
      }

      return result;
   }

   private static boolean inBounds(int gx, int gz) {
      return gx > 1 && gx < 239 && gz > 1 && gz < 239;
   }

   private static int idx(int gx, int gz) {
      return gz * 241 + gx;
   }
}
