package zb.pl.weapon;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GunMagazineTest {
    @Test
    void shotUpdatesBothOldAmmoCountersAndCanReloadWhileCoolingDown() {
        var magazine = new GunMagazine(Gun.PISTOL);
        assertFalse(magazine.startReload());
        assertEquals(GunMagazine.Fire.SHOT, magazine.fire());
        assertEquals(299, magazine.ammo());
        assertEquals(9, magazine.loaded());
        assertEquals(GunMagazine.Fire.BUSY, magazine.fire());
        assertTrue(magazine.startReload());
        for (int tick = 1; tick < 30; tick++) magazine.tick();
        assertTrue(magazine.reloading());
        assertEquals(9, magazine.loaded());
        magazine.tick();
        assertEquals(10, magazine.loaded());
        assertEquals(299, magazine.ammo());
        assertEquals(GunMagazine.Fire.SHOT, magazine.fire());
    }

    @Test
    void zeroDurationReloadFillsAnEmptyEchoMagazineOnce() {
        var source = new GunMagazine(Gun.PARALLAX);
        var echo = new GunMagazine(source, 0);
        assertEquals(0, echo.loaded());
        assertTrue(echo.startReload());
        assertEquals(Gun.PARALLAX.magazine(), echo.loaded());
        assertEquals(Gun.PARALLAX.ammo(), source.ammo());
        assertFalse(echo.busy());
        echo.tick();
        assertFalse(echo.startReload());
    }

    @Test
    void echoKeepsSharingReserveWhenTheSourceCopperGunOxidizes() {
        var source = new GunMagazine(Gun.COPPER_GUN);
        var echo = new GunMagazine(source, 1);
        assertEquals(GunMagazine.Fire.SHOT, source.fire());
        var oxidized = source.evolve(Gun.EXPOSED_COPPER_GUN);
        assertTrue(oxidized.busy());
        assertEquals(Gun.EXPOSED_COPPER_GUN.ammo(), echo.ammo());
        assertEquals(1, echo.loaded());
        assertTrue(echo.extraShot());
        assertEquals(echo.ammo(), oxidized.ammo());
        assertEquals(Gun.EXPOSED_COPPER_GUN.magazine(), oxidized.loaded());
    }
}
