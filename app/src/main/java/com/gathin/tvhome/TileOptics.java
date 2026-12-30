package com.gathin.tvhome;

final class TileOptics {
    private TileOptics() {}

    static int accent(int argb) {
        if (argb == 0) return -1;
        int color=0xff000000;
        for(int shift=0;shift<=16;shift+=8)
            color |= (((argb >>> shift & 255)+510)/3) << shift;
        return color;
    }

    static float hue(String pkg,float hue,float saturation,float value) {
        if(pkg.contains("youtube")) return 355f;
        return saturation<.24f || value<.22f ? Math.floorMod(pkg.hashCode(),360) : hue;
    }

    static float markScale(int width,int height) {
        return width<=0 || height<=0 ? 0f : Math.min(168f/width,80f/height);
    }

    static float smooth(float t) {
        float x=Math.min(1,Math.max(0,t));
        return x*x*(3-2*x);
    }
}
