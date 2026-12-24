package com.speedboatauto.track;

public class TrackSlice {
   public final double centerX;
   public final double y;
   public final double centerZ;
   public final double tangentX;
   public final double tangentZ;
   public final double rightX;
   public final double rightZ;
   public final double leftWidth;
   public final double rightWidth;

   public TrackSlice(
      double centerX, double y, double centerZ, double tangentX, double tangentZ, double rightX, double rightZ, double leftWidth, double rightWidth
   ) {
      this.centerX = centerX;
      this.y = y;
      this.centerZ = centerZ;
      this.tangentX = tangentX;
      this.tangentZ = tangentZ;
      this.rightX = rightX;
      this.rightZ = rightZ;
      this.leftWidth = leftWidth;
      this.rightWidth = rightWidth;
   }
}
