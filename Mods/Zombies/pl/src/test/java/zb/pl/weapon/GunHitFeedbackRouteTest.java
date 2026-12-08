package zb.pl.weapon;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

final class GunHitFeedbackRouteTest {
    @Test
    void onlyGunStrikesOnTheSharedDamageRouteGetTheCommonConfirmation() {
        assertTrue(GunModule.HitFeedbackRoute.COMMON_DAMAGE.playsConfirmation(true));
        assertFalse(GunModule.HitFeedbackRoute.COMMON_DAMAGE.playsConfirmation(false));
        assertFalse(GunModule.HitFeedbackRoute.SPECIAL_DAMAGE.playsConfirmation(true));
        assertFalse(GunModule.HitFeedbackRoute.SPECIAL_DAMAGE.playsConfirmation(false));
    }
}
