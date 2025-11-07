package org.arcus.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.zxing.WriterException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.arcus.model.OAuthSession;
import org.arcus.model.OAuthStatusUpdate;
import org.arcus.util.CryptoUtil;
import org.arcus.util.QrCodeGenerator;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.*;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Service for handling OAuth headless authentication flow
 */
@ApplicationScoped
public class OAuthService
{
    private static final Logger LOG = Logger.getLogger(OAuthService.class);

    private static final String SCOPE = "demo";
    private static final String RESPONSE_TYPE = "code";
    private static final String CLIENT_ID = "d3d75278-4894-4379-9a5b-daa4d92a29ca";
    private static final String CLIENT_SECRET = "bvI8zAklHnWusDLmv/kG6I1OaiQ3ri5M";
    private static final String ENDPOINT_AUTHORIZE = "https://api.oauth-headless.kpn.access.ubiqu-sandbox.com/authorize/";
    private static final String ENDPOINT_POLL = "https://api.oauth-headless.kpn.access.ubiqu-sandbox.com/authorize/";
    private static final String ENDPOINT_TOKEN = "https://api.oauth-headless.kpn.access.ubiqu-sandbox.com/token/";
    private static final String ENDPOINT_USERINFO = "https://api.oauth-headless.kpn.access.ubiqu-sandbox.com/user_info/";

    private static final String MSG_SUCCESS_AUTHENTICATION = "Authentication successful";
    private static final String MSG_ERROR_AUTHORIZATION_FAILED_PREFIX = "Authorization failed: ";
    private static final String MSG_ERROR_SESSION_NOT_FOUND_PREFIX = "Session not found: ";
    private static final String MSG_ERROR_TIMEOUT_WAITING_FOR_AUTHORIZATION = "Timeout waiting for authorization";
    private static final String MSG_ERROR_OAUTH_FLOW_FAILED = "OAuth flow failed";
    private static final String MSG_ERROR_FAILED_TO_INITIALIZE_SESSION = "Failed to initialize OAuth session";

    private static final int HTTP_OK = 200;
    private static final int HTTP_CLIENT_TIMEOUT_SECONDS = 10;
    private static final int POLL_MAX_ATTEMPTS = 20;
    private static final int POLL_INTERVAL_MILLISECONDS = 5000;
    private static final int POLL_STATUS_AUTHORIZED = 2;
    private static final int QR_CODE_WIDTH_PIXELS = 400;
    private static final int QR_CODE_HEIGHT_PIXELS = 400;
    private static final int DEEPLINK_VERSION = 1;

    private final ObjectMapper mObjectMapper;
    private final HttpClient mHttpClient;

    private final Map<String, OAuthSession> mSessions;

    @Inject
    QrCodeGenerator mQrCodeGenerator;

    @Inject
    CryptoUtil mCryptoUtil;

    public OAuthService()
    {
        mObjectMapper = new ObjectMapper();
        mHttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(HTTP_CLIENT_TIMEOUT_SECONDS)).build();
        mSessions = new ConcurrentHashMap<>();
    }

    /**
     * Initialize a new OAuth session with QR code
     *
     * @return OAuthSession containing QR code and session details
     * @throws OAuthException If initialization fails
     */
    public OAuthSession initializeSession() throws OAuthException
    {
        try
        {
            String lSessionId = UUID.randomUUID().toString();

            // Generate RSA key pair
            KeyPair lKeyPair = mCryptoUtil.generateRsaKeyPair();
            RSAPrivateKey lPrivateKey = (RSAPrivateKey) lKeyPair.getPrivate();
            RSAPublicKey lPublicKey = (RSAPublicKey) lKeyPair.getPublic();

            String lPublicPem = mCryptoUtil.toPem("PUBLIC KEY", lPublicKey.getEncoded());
            LOG.infof("Generated RSA key pair for session %s", lSessionId);

            // Call authorize endpoint
            ObjectNode lAuthRequest = mObjectMapper.createObjectNode();
            lAuthRequest.put("scope", SCOPE);
            lAuthRequest.put("response_type", RESPONSE_TYPE);
            lAuthRequest.put("public_key", lPublicPem);
            lAuthRequest.put("client_id", CLIENT_ID);

            HttpRequest lHttpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(ENDPOINT_AUTHORIZE))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(lAuthRequest.toString()))
                    .build();

            HttpResponse<String> lResponse = mHttpClient.send(lHttpRequest, HttpResponse.BodyHandlers.ofString());

            if (lResponse.statusCode() != HTTP_OK)
            {
                LOG.errorf("Authorization failed: %d %s", lResponse.statusCode(), lResponse.body());
                throw new OAuthException(MSG_ERROR_AUTHORIZATION_FAILED_PREFIX + lResponse.statusCode());
            }

            JsonNode lAuthResponse = mObjectMapper.readTree(lResponse.body());
            String lAuthUuid = lAuthResponse.get("uuid").asText();
            String lNonce = lAuthResponse.get("nonce").asText();

            // Generate deeplink and QR code
            String lDeeplink = "ubiqu://?method=identify&nonce=" + lNonce + "&version=" + DEEPLINK_VERSION + "&use";
            String lQrCodeBase64 = mQrCodeGenerator.generateQrCodeBase64(lDeeplink, QR_CODE_WIDTH_PIXELS, QR_CODE_HEIGHT_PIXELS);

            LOG.infof("OAuth session initialized: %s (auth UUID: %s)", lSessionId, lAuthUuid);

            OAuthSession lSession = new OAuthSession(lSessionId, lQrCodeBase64, lDeeplink, lAuthUuid, lPrivateKey);
            mSessions.put(lSessionId, lSession);

            return lSession;

        }
        catch (NoSuchAlgorithmException | IOException | InterruptedException | WriterException e)
        {
            LOG.error(MSG_ERROR_FAILED_TO_INITIALIZE_SESSION, e);
            throw new OAuthException(MSG_ERROR_FAILED_TO_INITIALIZE_SESSION, e);
        }
    }

    /**
     * Complete the OAuth flow by polling for authorization and exchanging for tokens
     *
     * @param pSessionId      Session ID
     * @param pStatusCallback Callback for status updates
     * @throws OAuthException If OAuth flow fails
     */
    public void completeOAuthFlow(String pSessionId, Consumer<OAuthStatusUpdate> pStatusCallback) throws OAuthException
    {
        OAuthSession lSession = mSessions.get(pSessionId);

        if (lSession == null)
        {
            throw new OAuthException(MSG_ERROR_SESSION_NOT_FOUND_PREFIX + pSessionId);
        }

        try
        {
            pStatusCallback.accept(OAuthStatusUpdate.authenticating());

            // Poll for authorization code
            String lAuthorizationCode = pollForAuthorizationCode(lSession.getAuthUuid(), pStatusCallback);

            if (lAuthorizationCode == null)
            {
                throw new OAuthException(MSG_ERROR_TIMEOUT_WAITING_FOR_AUTHORIZATION);
            }

            // Sign the authorization code
            byte[] lCodeBytes = mCryptoUtil.hexToBytes(lAuthorizationCode);
            Signature lSignature = Signature.getInstance("SHA256withRSA");
            lSignature.initSign(lSession.getPrivateKey());
            lSignature.update(lCodeBytes);
            String lSignatureHex = mCryptoUtil.bytesToHex(lSignature.sign());

            LOG.infof("Authorization code signed for session %s", pSessionId);

            // Exchange for token
            ObjectNode lTokenRequest = mObjectMapper.createObjectNode();
            lTokenRequest.put("grant_type", "authorization_code");
            lTokenRequest.put("code", lAuthorizationCode);
            lTokenRequest.put("signature", lSignatureHex);
            lTokenRequest.put("client_secret", CLIENT_SECRET);
            lTokenRequest.put("client_id", CLIENT_ID);

            HttpRequest lTokenHttpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(ENDPOINT_TOKEN))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(lTokenRequest.toString()))
                    .build();

            HttpResponse<String> lTokenResponse = mHttpClient.send(lTokenHttpRequest, HttpResponse.BodyHandlers.ofString());
            JsonNode lTokenJson = mObjectMapper.readTree(lTokenResponse.body());

            String lAccessToken = lTokenJson.get("access_token").asText();
            LOG.infof("Access token received for session %s", pSessionId);

            // Get user info
            HttpRequest lUserRequest = HttpRequest.newBuilder()
                    .uri(URI.create(ENDPOINT_USERINFO))
                    .header("Authorization", "Bearer " + lAccessToken)
                    .GET().build();

            HttpResponse<String> lUserResponse = mHttpClient.send(lUserRequest, HttpResponse.BodyHandlers.ofString());
            LOG.infof("User info retrieved for session %s: %s", pSessionId, lUserResponse.body());

            pStatusCallback.accept(OAuthStatusUpdate.success(MSG_SUCCESS_AUTHENTICATION));

        }
        catch (IOException | InterruptedException | NoSuchAlgorithmException | InvalidKeyException | SignatureException pException)
        {
            LOG.error("OAuth flow failed for session " + pSessionId, pException);
            throw new OAuthException(MSG_ERROR_OAUTH_FLOW_FAILED, pException);
        }
        finally
        {
            mSessions.remove(pSessionId);
        }
    }

    /**
     * Use polling because the callback URL is a little more work in a POC
     */
    private String pollForAuthorizationCode(String pAuthUuid, Consumer<OAuthStatusUpdate> pStatusCallback) throws IOException, InterruptedException
    {
        for (int i = 0; i < POLL_MAX_ATTEMPTS; i++)
        {
            HttpRequest lPollRequest = HttpRequest.newBuilder()
                    .uri(URI.create(ENDPOINT_POLL + pAuthUuid + "/"))
                    .GET().build();

            HttpResponse<String> lPollResponse = mHttpClient.send(lPollRequest, HttpResponse.BodyHandlers.ofString());
            JsonNode lPollJson = mObjectMapper.readTree(lPollResponse.body());

            int lStatus = lPollJson.get("status").asInt();

            if (lStatus == POLL_STATUS_AUTHORIZED)
            {
                JsonNode lCodeNode = lPollJson.get("authorization_code");

                if (lCodeNode != null && !lCodeNode.isNull())
                {
                    return lCodeNode.asText();
                }
            }

            if (i < POLL_MAX_ATTEMPTS - 1)
            {
                Thread.sleep(POLL_INTERVAL_MILLISECONDS);
            }
        }

        return null;
    }

    /**
     * Custom exception for OAuth-related errors
     */
    public static class OAuthException extends Exception
    {
        public OAuthException(String pMessage)
        {
            super(pMessage);
        }

        public OAuthException(String pMessage, Throwable pCause)
        {
            super(pMessage, pCause);
        }
    }
}
