package com.esd.erp.security;

import com.esd.erp.exception.InvalidCredentialsException;
import com.esd.erp.exception.ServiceUnavailableException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.Locale;

/**
 * Verifies the ID token produced by "Sign in with Google" in the browser.
 * Checks: Google's signature, expiry, issuer (accounts.google.com) and that the
 * token was issued for OUR client id (audience). Also requires a verified email.
 */
@Component
public class GoogleTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(@Value("${app.google.client-id}") String clientId) {
        if (clientId == null || clientId.startsWith("YOUR_CLIENT_ID")) {
            log.warn("app.google.client-id is not set - Google login will fail until you configure it");
        }
        this.verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(clientId))
                .build();
    }

    public GoogleUser verify(String idToken) {
        GoogleIdToken token;
        try {
            token = verifier.verify(idToken);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new InvalidCredentialsException("Invalid Google sign-in token");
        } catch (IOException ex) {
            throw new ServiceUnavailableException("Could not contact Google to verify sign-in. Try again.", ex);
        }
        if (token == null) {
            throw new InvalidCredentialsException("Invalid or expired Google sign-in token");
        }

        GoogleIdToken.Payload p = token.getPayload();
        if (p.getEmail() == null || !Boolean.TRUE.equals(p.getEmailVerified())) {
            throw new InvalidCredentialsException("Google account email is not verified");
        }
        return new GoogleUser(
                p.getEmail().trim().toLowerCase(Locale.ROOT),
                (String) p.get("name"),
                (String) p.get("picture"));
    }

    public record GoogleUser(String email, String name, String pictureUrl) {
    }
}
