package zb.pl.presentation;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SleepingPlayerTest {
    @Test void preservesEverySkinPropertyOnANewPlayerIdentity() {
        var source = new GameProfile(UUID.randomUUID(), "DownedUser");
        source.getProperties().put("textures", new Property("textures", "skin-one", "signature-one"));
        source.getProperties().put("textures", new Property("textures", "skin-two", "signature-two"));

        var sleeping = SleepingPlayer.skinProfile(source);

        assertNotEquals(source.getId(), sleeping.getId());
        assertEquals(source.getId().hashCode(), sleeping.getId().hashCode());
        assertEquals(source.getName(), sleeping.getName());
        assertEquals(source.getProperties().get("textures"), sleeping.getProperties().get("textures"));
        assertEquals(2, sleeping.getProperties().get("textures").size());
    }
}
