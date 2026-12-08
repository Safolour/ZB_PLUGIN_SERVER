package zb.pl.weapon;

/** Divides stored summer heat using the old whole-point split and first-pellet fraction. */
final class SummerBurst {
    private SummerBurst() { }

    static int[] damage(int heat, int baseTenths) {
        if (heat <= 0) return new int[0];
        int count = Math.min(60, heat);
        long total = (long) heat * baseTenths;
        long whole = total / 10;
        int extraPellets = (int) (whole % count);
        int normal = (int) (whole / count * 10);
        int[] distribution = new int[count];
        for (int i = 0; i < count; i++) distribution[i] = normal + (i < extraPellets ? 10 : 0);
        distribution[0] += (int) (total % 10);
        return distribution;
    }
}
