package me.danialisntcool.factionfriction.core.client;

public record Eye(double x, double y, double z, float yaw, float pitch, float fov) {
    private static final double NEAR = 0.05;

    public record Spot(int x, int y, boolean inside) {}

    public double distance(double targetX, double targetY, double targetZ) {
        return Math.sqrt((targetX - x) * (targetX - x) + (targetY - y) * (targetY - y) + (targetZ - z) * (targetZ - z));
    }

    public Spot project(double targetX, double targetY, double targetZ, int width, int height, int side, int top, int bottom) {
        double dx = targetX - x;
        double dy = targetY - y;
        double dz = targetZ - z;
        double turn = Math.toRadians(yaw);
        double tilt = Math.toRadians(pitch);
        double ahead = -dx * Math.sin(turn) * Math.cos(tilt) - dy * Math.sin(tilt) + dz * Math.cos(turn) * Math.cos(tilt);
        double right = -dx * Math.cos(turn) - dz * Math.sin(turn);
        double down = dx * Math.sin(turn) * Math.sin(tilt) - dy * Math.cos(tilt) - dz * Math.cos(turn) * Math.sin(tilt);
        double centerX = width / 2.0;
        double centerY = height / 2.0;
        double offsetX;
        double offsetY;
        if (ahead > NEAR) {
            double scale = centerY / Math.tan(Math.toRadians(fov) / 2) / ahead;
            offsetX = right * scale;
            offsetY = down * scale;
        } else {
            double length = Math.max(1e-6, Math.hypot(right, down));
            offsetX = right / length * (width + height);
            offsetY = down / length * (width + height);
        }
        double fit = Math.min(1, Math.min(offsetX == 0 ? 1 : (centerX - side) / Math.abs(offsetX),
            offsetY == 0 ? 1 : (offsetY < 0 ? centerY - top : centerY - bottom) / Math.abs(offsetY)));
        return new Spot((int) Math.round(centerX + offsetX * fit), (int) Math.round(centerY + offsetY * fit), ahead > NEAR && fit == 1);
    }
}
