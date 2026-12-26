package com.parking.server;

import com.parking.common.ParkingServiceException;
import com.parking.common.dto.UserInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests du magasin d'utilisateurs: comptes, jetons, roles, cas limites. */
class UserStoreTest {

    @TempDir
    Path tempDir;

    private UserStore store() throws IOException {
        return new UserStore(TestSupport.usersFile(tempDir));
    }

    @Test
    void loginValideDelivreJetonEtRole() throws Exception {
        UserStore store = store();
        UserInfo admin = store.login("admin", "admin123");
        assertEquals("ADMIN", admin.getRole());
        assertEquals("admin", admin.getUsername());
        UserInfo user = store.login("user1", "user123");
        assertEquals("USER", user.getRole());
        assertNotEquals(admin.getToken(), user.getToken());
        assertEquals("admin", store.requireValidToken(admin.getToken()));
        assertEquals("USER", store.roleOf("user1"));
        assertEquals("USER", store.roleOf("inconnu"));
    }

    @Test
    void mauvaisMotDePasseOuCompteInconnuRefuse() throws Exception {
        UserStore store = store();
        assertThrows(ParkingServiceException.class, () -> store.login("admin", "mauvais"));
        assertThrows(ParkingServiceException.class, () -> store.login("inconnu", "admin123"));
    }

    @Test
    void identifiantsNulsOuVidesRefusesSansPlantage() throws Exception {
        UserStore store = store();
        assertThrows(ParkingServiceException.class, () -> store.login(null, "admin123"));
        assertThrows(ParkingServiceException.class, () -> store.login("admin", null));
        assertThrows(ParkingServiceException.class, () -> store.login("", "admin123"));
        assertThrows(ParkingServiceException.class, () -> store.login("admin", ""));
        assertThrows(ParkingServiceException.class, () -> store.requireValidToken(null));
        assertThrows(ParkingServiceException.class, () -> store.requireValidToken(""));
    }

    @Test
    void jetonInvalideOuPerduRefuseEtAdminRequisPourLesExports() throws Exception {
        UserStore store = store();
        assertThrows(ParkingServiceException.class, () -> store.requireValidToken("jeton-absent"));
        UserInfo user = store.login("user1", "user123");
        assertThrows(ParkingServiceException.class, () -> store.requireAdmin(user.getToken()));
        UserInfo admin = store.login("admin", "admin123");
        assertEquals("admin", store.requireAdmin(admin.getToken()));
    }

    @Test
    void fichierUtilisateursAbsentLeve() {
        assertThrows(IOException.class,
                () -> new UserStore(tempDir.resolve("absent.properties").toString()));
    }

    @Test
    void sha256Reference() {
        // Valeur de reference SHA-256 de la chaine vide (verification du format hexa).
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                UserStore.sha256(""));
        assertEquals(UserStore.sha256("admin123"), UserStore.sha256("admin123"));
        assertNotEquals(UserStore.sha256("admin123"), UserStore.sha256("admin124"));
    }

    @Test
    void fichierAvecEntreesIncoherentesEstIgnoreSansCasserLesAutres() throws Exception {
        Path bad = Files.createTempFile(tempDir, "bad-", ".properties");
        Files.writeString(bad, "admin=" + UserStore.sha256("admin123") + ":ADMIN\n"
                + "sansrole=nimportequoi\n");
        UserStore store = new UserStore(bad.toString());
        assertEquals("ADMIN", store.login("admin", "admin123").getRole());
        assertThrows(ParkingServiceException.class, () -> store.login("sansrole", "nimportequoi"));
    }
}
