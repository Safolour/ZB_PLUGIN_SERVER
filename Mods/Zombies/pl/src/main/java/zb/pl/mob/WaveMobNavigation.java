package zb.pl.mob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.scoreboard.AbstractTeam.CollisionRule;

/** Common navigation range and collision group used by authored wave enemies. */
public final class WaveMobNavigation {
    private static final String TEAM = "mob";
    private static final int FOLLOW_RANGE = 128;

    private WaveMobNavigation() { }

    public static void register(MobEntity body) {
        var followRange = body.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (followRange != null) followRange.setBaseValue(FOLLOW_RANGE);
        var board = body.getWorld().getScoreboard();
        var team = board.getTeam(TEAM);
        if (team == null) team = board.addTeam(TEAM);
        if (team.getCollisionRule() != CollisionRule.PUSH_OTHER_TEAMS) team.setCollisionRule(CollisionRule.PUSH_OTHER_TEAMS);
        if (team.isFriendlyFireAllowed()) team.setFriendlyFireAllowed(false);
        board.addScoreHolderToTeam(body.getNameForScoreboard(), team);
    }

    public static void remove(Entity body) {
        var team = body.getScoreboardTeam();
        if (team != null && TEAM.equals(team.getName())) {
            body.getWorld().getScoreboard().removeScoreHolderFromTeam(body.getNameForScoreboard(), team);
        }
    }
}
