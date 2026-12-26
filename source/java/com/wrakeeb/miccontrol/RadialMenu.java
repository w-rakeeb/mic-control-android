package com.wrakeeb.miccontrol;

final class RadialMenu {
    private RadialMenu() {}

    static int[][] place(int[] area, int[] anchor, int count, int size, int gap) {
        double cx = (anchor[0] + anchor[2]) / 2.0;
        double cy = (anchor[1] + anchor[3]) / 2.0;
        double inward = cx < (area[0] + area[2]) / 2.0 ? 0 : 180;
        int direction = inward == 0 ? 1 : -1;
        for (double radius : new double[]{size * 1.6, size * 1.9, size * 2.2, size * 3.2, size * 4.2}) {
            double step = radius <= size * 2.2 ? 40 : 20;
            for (int turn : new int[]{0, 30, -30, 45, -45, 60, -60, 90, -90, 120, -120, 135, -135, 150, -150, 180}) {
                int[][] positions = new int[count][2];
                boolean fits = true;
                for (int i = 0; i < count; i++) {
                    double angle = Math.toRadians(inward + turn + (i - (count - 1) / 2.0) * step * direction);
                    int x = (int) Math.round(cx + Math.cos(angle) * radius - size / 2.0);
                    int y = (int) Math.round(cy + Math.sin(angle) * radius - size / 2.0);
                    if (x < area[0] || y < area[1] || x + size > area[2] || y + size > area[3]
                            || (x < anchor[2] + gap && x + size > anchor[0] - gap
                            && y < anchor[3] + gap && y + size > anchor[1] - gap)) {
                        fits = false;
                        break;
                    }
                    if (i > 0 && Math.abs(x - positions[i - 1][0]) < size
                            && Math.abs(y - positions[i - 1][1]) < size) {
                        fits = false;
                        break;
                    }
                    positions[i] = new int[]{x, y};
                }
                if (fits) return positions;
            }
        }
        return null;
    }
}
