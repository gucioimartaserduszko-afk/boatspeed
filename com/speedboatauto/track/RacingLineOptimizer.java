package com.speedboatauto.track;

import com.speedboatauto.config.SpeedboatConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_243;
import net.minecraft.class_3532;

public class RacingLineOptimizer {
   public static List<RacingLineOptimizer.PathNode> optimize(List<TrackSlice> slices, class_243 boatPos, SpeedboatConfig config) {
      int n = slices.size();
      if (n < 3) {
         return List.of();
      } else {
         double[] offsets = new double[n];
         double[] minOff = new double[n];
         double[] maxOff = new double[n];
         double margin = Math.max(0.8, config.wallMargin);

         for (int i = 0; i < n; i++) {
            TrackSlice s = slices.get(i);
            double safeLeft = Math.max(0.0, s.leftWidth - margin);
            double safeRight = Math.max(0.0, s.rightWidth - margin);
            minOff[i] = -safeLeft;
            maxOff[i] = safeRight;
            offsets[i] = 0.0;
         }

         TrackSlice s0 = slices.get(0);
         double boatLat = (boatPos.field_1352 - s0.centerX) * s0.rightX + (boatPos.field_1350 - s0.centerZ) * s0.rightZ;
         offsets[0] = class_3532.method_15350(boatLat * 0.75, minOff[0], maxOff[0]);

         for (int iter = 0; iter < 48; iter++) {
            for (int i = 1; i < n - 1; i++) {
               TrackSlice prev = slices.get(i - 1);
               TrackSlice curr = slices.get(i);
               TrackSlice next = slices.get(i + 1);
               double px = prev.centerX + prev.rightX * offsets[i - 1];
               double pz = prev.centerZ + prev.rightZ * offsets[i - 1];
               double nx = next.centerX + next.rightX * offsets[i + 1];
               double nz = next.centerZ + next.rightZ * offsets[i + 1];
               double midX = 0.5 * (px + nx);
               double midZ = 0.5 * (pz + nz);
               if (i >= 2 && i <= n - 3) {
                  TrackSlice prev2 = slices.get(i - 2);
                  TrackSlice next2 = slices.get(i + 2);
                  double p2x = prev2.centerX + prev2.rightX * offsets[i - 2];
                  double p2z = prev2.centerZ + prev2.rightZ * offsets[i - 2];
                  double n2x = next2.centerX + next2.rightX * offsets[i + 2];
                  double n2z = next2.centerZ + next2.rightZ * offsets[i + 2];
                  midX = 0.72 * midX + 0.28 * 0.5 * (p2x + n2x);
                  midZ = 0.72 * midZ + 0.28 * 0.5 * (p2z + n2z);
               }

               double targetOffset = (midX - curr.centerX) * curr.rightX + (midZ - curr.centerZ) * curr.rightZ;
               double relaxed = offsets[i] + 0.7 * (targetOffset - offsets[i]);
               offsets[i] = class_3532.method_15350(relaxed, minOff[i], maxOff[i]);
            }
         }

         for (int iter = 0; iter < 20; iter++) {
            for (int i = 2; i < n - 2; i++) {
               TrackSlice p2 = slices.get(i - 2);
               TrackSlice p1 = slices.get(i - 1);
               TrackSlice curr = slices.get(i);
               TrackSlice n1 = slices.get(i + 1);
               TrackSlice n2 = slices.get(i + 2);
               double p2x = p2.centerX + p2.rightX * offsets[i - 2];
               double p2z = p2.centerZ + p2.rightZ * offsets[i - 2];
               double p1x = p1.centerX + p1.rightX * offsets[i - 1];
               double p1z = p1.centerZ + p1.rightZ * offsets[i - 1];
               double n1x = n1.centerX + n1.rightX * offsets[i + 1];
               double n1z = n1.centerZ + n1.rightZ * offsets[i + 1];
               double n2x = n2.centerX + n2.rightX * offsets[i + 2];
               double n2z = n2.centerZ + n2.rightZ * offsets[i + 2];
               double cubicX = (4.0 * (p1x + n1x) - (p2x + n2x)) / 6.0;
               double cubicZ = (4.0 * (p1z + n1z) - (p2z + n2z)) / 6.0;
               double targetOffset = (cubicX - curr.centerX) * curr.rightX + (cubicZ - curr.centerZ) * curr.rightZ;
               double relaxed = offsets[i] + 0.35 * (targetOffset - offsets[i]);
               offsets[i] = class_3532.method_15350(relaxed, minOff[i], maxOff[i]);
            }
         }

         for (int pass = 0; pass < 2; pass++) {
            for (int i = 1; i < n - 1; i++) {
               double avg = 0.5 * (offsets[i - 1] + offsets[i + 1]);
               double diff = offsets[i] - avg;
               if (Math.abs(diff) > 1.2) {
                  offsets[i] = class_3532.method_15350(avg + Math.copySign(1.2, diff), minOff[i], maxOff[i]);
               }
            }
         }

         double[] px = new double[n];
         double[] pz = new double[n];

         for (int ix = 0; ix < n; ix++) {
            TrackSlice s = slices.get(ix);
            px[ix] = s.centerX + s.rightX * offsets[ix];
            pz[ix] = s.centerZ + s.rightZ * offsets[ix];
         }

         double[] tx = new double[n];
         double[] tz = new double[n];
         double[] kappa = new double[n];
         double[] speed = new double[n];

         for (int ix = 0; ix < n; ix++) {
            int iPrev = Math.max(0, ix - 1);
            int iNext = Math.min(n - 1, ix + 1);
            double dx = px[iNext] - px[iPrev];
            double dz = pz[iNext] - pz[iPrev];
            double len = Math.hypot(dx, dz);
            if (len < 1.0E-5) {
               tx[ix] = slices.get(ix).tangentX;
               tz[ix] = slices.get(ix).tangentZ;
            } else {
               tx[ix] = dx / len;
               tz[ix] = dz / len;
            }

            if (ix > 0 && ix < n - 1) {
               double ax = px[ix] - px[ix - 1];
               double az = pz[ix] - pz[ix - 1];
               double bx = px[ix + 1] - px[ix];
               double bz = pz[ix + 1] - pz[ix];
               double cx = px[ix + 1] - px[ix - 1];
               double cz = pz[ix + 1] - pz[ix - 1];
               double denom = Math.hypot(ax, az) * Math.hypot(bx, bz) * Math.hypot(cx, cz);
               if (denom > 1.0E-5) {
                  double cross = ax * bz - az * bx;
                  kappa[ix] = 2.0 * cross / denom;
               }
            }
         }

         kappa[0] = kappa[1];
         kappa[n - 1] = kappa[n - 2];
         double maxIceSpeed = 72.7;

         for (int ix = 0; ix < n; ix++) {
            double absK = Math.abs(kappa[ix]);
            if (absK < 0.015) {
               speed[ix] = maxIceSpeed;
            } else {
               double cornerV = Math.sqrt(30.0 / absK);
               speed[ix] = class_3532.method_15350(cornerV, 14.0, maxIceSpeed);
            }
         }

         double accelAllowance = 20.0;

         for (int ixx = 1; ixx < n; ixx++) {
            double ds = Math.hypot(px[ixx] - px[ixx - 1], pz[ixx] - pz[ixx - 1]);
            double reachable = Math.sqrt(speed[ixx - 1] * speed[ixx - 1] + 2.0 * accelAllowance * ds);
            speed[ixx] = Math.min(speed[ixx], reachable);
         }

         double decelAllowance = 18.0;

         for (int ixx = n - 2; ixx >= 0; ixx--) {
            double ds = Math.hypot(px[ixx + 1] - px[ixx], pz[ixx + 1] - pz[ixx]);
            double maxEntry = Math.sqrt(speed[ixx + 1] * speed[ixx + 1] + 2.0 * decelAllowance * ds);
            speed[ixx] = Math.min(speed[ixx], maxEntry);
         }

         List<RacingLineOptimizer.PathNode> nodes = new ArrayList<>(n);

         for (int ixx = 0; ixx < n; ixx++) {
            TrackSlice s = slices.get(ixx);
            double lx = s.centerX - s.rightX * s.leftWidth;
            double lz = s.centerZ - s.rightZ * s.leftWidth;
            double rx = s.centerX + s.rightX * s.rightWidth;
            double rz = s.centerZ + s.rightZ * s.rightWidth;
            nodes.add(
               new RacingLineOptimizer.PathNode(
                  px[ixx],
                  s.y,
                  pz[ixx],
                  s.centerX,
                  s.centerZ,
                  s.rightX,
                  s.rightZ,
                  tx[ixx],
                  tz[ixx],
                  kappa[ixx],
                  speed[ixx],
                  lx,
                  lz,
                  rx,
                  rz,
                  minOff[ixx],
                  maxOff[ixx],
                  offsets[ixx]
               )
            );
         }

         return nodes;
      }
   }

   public static class PathNode {
      public final double x;
      public final double y;
      public final double z;
      public final double centerX;
      public final double centerZ;
      public final double rightX;
      public final double rightZ;
      public final double tangentX;
      public final double tangentZ;
      public final double curvature;
      public final double targetSpeedBps;
      public final double leftEdgeX;
      public final double leftEdgeZ;
      public final double rightEdgeX;
      public final double rightEdgeZ;
      public final double leftSafeOffset;
      public final double rightSafeOffset;
      public final double lineOffset;

      public PathNode(
         double x,
         double y,
         double z,
         double centerX,
         double centerZ,
         double rightX,
         double rightZ,
         double tangentX,
         double tangentZ,
         double curvature,
         double targetSpeedBps,
         double leftEdgeX,
         double leftEdgeZ,
         double rightEdgeX,
         double rightEdgeZ,
         double leftSafeOffset,
         double rightSafeOffset,
         double lineOffset
      ) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.centerX = centerX;
         this.centerZ = centerZ;
         this.rightX = rightX;
         this.rightZ = rightZ;
         this.tangentX = tangentX;
         this.tangentZ = tangentZ;
         this.curvature = curvature;
         this.targetSpeedBps = targetSpeedBps;
         this.leftEdgeX = leftEdgeX;
         this.leftEdgeZ = leftEdgeZ;
         this.rightEdgeX = rightEdgeX;
         this.rightEdgeZ = rightEdgeZ;
         this.leftSafeOffset = leftSafeOffset;
         this.rightSafeOffset = rightSafeOffset;
         this.lineOffset = lineOffset;
      }
   }
}
