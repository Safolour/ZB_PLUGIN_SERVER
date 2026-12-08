package zb.pl.weapon;

/** The old reserve number includes rounds still in the magazine. */
public final class GunMagazine {
    public enum Fire { SHOT, BUSY, EMPTY }

    private final int capacity, clipSize, interval, reloadDuration;
    private int activeInterval, activeReload;
    private final Reserve reserve;
    private int loaded;
    private int cooldown;
    private int reload;
    private int speed = 100;

    public GunMagazine(Gun gun) { this(gun.ammo(), gun.magazine(), gun.shotIntervalTicks(), gun.reloadTicks(), new Reserve(), 0); refill(); }

    public GunMagazine(BlueprintRoll blueprint) {
        this(blueprint.ammo(), blueprint.clip(), blueprint.interval(), blueprint.reload(), new Reserve(), 0);
        refill();
    }

    public GunMagazine(GunMagazine source, int previousLoaded) {
        this(source.capacity, source.clipSize, source.interval, source.reloadDuration, source.reserve, previousLoaded);
    }

    private GunMagazine(int total, int clip, int interval, int reload, Reserve reserve, int previousLoaded) {
        capacity = total;
        clipSize = clip;
        this.interval = interval;
        reloadDuration = reload;
        kinetics(interval, reload);
        this.reserve = reserve;
        loaded = Math.min(previousLoaded, Math.min(reserve.ammo, clipSize));
    }

    public int capacity() { return capacity * reserve.multiplier; }

    public void configure(boolean doubled, boolean quickFire) {
        reserve.multiplier = doubled ? 2 : 1;
        reserve.ammo = Math.min(reserve.ammo, capacity());
        speed = quickFire ? 75 : 100;
    }

    void kinetics(int interval, int reload) {
        activeInterval = interval;
        activeReload = reload;
    }

    private int rate() { return Math.max(1, activeInterval * speed / 100); }

    public void resetShotCooldown() { cooldown = rate(); }

    public GunMagazine evolve(Gun next) {
        var output = new GunMagazine(next.ammo(), next.magazine(), next.shotIntervalTicks(), next.reloadTicks(), reserve, loaded());
        output.configure(reserve.multiplier == 2, speed == 75);
        output.cooldown = cooldown;
        output.reload = reload;
        return output;
    }

    public boolean triggerWithoutAmmo() {
        if (reload > 0 || cooldown > 0) return false;
        cooldown = rate();
        return true;
    }

    public void refill() {
        reload = 0;
        cooldown = 0;
        reserve.ammo = capacity();
        loaded = Math.min(clipSize, reserve.ammo);
    }

    public void restore(int remaining, int inMagazine) {
        reserve.ammo = Math.clamp(remaining, 0, capacity());
        loaded = Math.clamp(inMagazine, 0, Math.min(reserve.ammo, clipSize));
        reload = cooldown = 0;
    }

    public Fire fire() {
        if (reserve.ammo == 0) return Fire.EMPTY;
        if (reload > 0 || cooldown > 0 || loaded == 0) return Fire.BUSY;
        consumeRound();
        cooldown = rate();
        return Fire.SHOT;
    }

    public boolean extraShot() {
        if (reload > 0 || loaded == 0 || reserve.ammo == 0) return false;
        consumeRound();
        return true;
    }

    private void consumeRound() {
        loaded--;
        reserve.ammo--;
    }

    public boolean startReload() {
        int loadable = Math.min(reserve.ammo, clipSize);
        if (reload > 0 || loaded >= loadable) return false;
        if (activeReload == 0) loaded = loadable;
        else reload = activeReload;
        return true;
    }

    public void tick() {
        if (cooldown > 0) cooldown--;
        if (reload > 0 && --reload == 0) loaded = Math.min(reserve.ammo, clipSize);
    }

    public int ammo() { return reserve.ammo; }
    public int loaded() { return Math.min(loaded, reserve.ammo); }
    public boolean reloading() { return reload > 0; }
    public boolean busy() { return cooldown > 0 || reload > 0; }
    public int displayDamage() { return reserve.ammo == 0 ? 9000 : Math.min(9999, reload * 10000 / Math.max(1, activeReload)); }
    public float progress() { return Math.max(0, 1.0f - (float) cooldown / rate()); }

    private static final class Reserve { int ammo, multiplier = 1; }
}
