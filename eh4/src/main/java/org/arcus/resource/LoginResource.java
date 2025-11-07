package org.arcus.resource;

import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.arcus.model.OAuthSession;
import org.arcus.service.OAuthService;
import org.arcus.websocket.OAuthWebSocketHandler;
import org.jboss.logging.Logger;

/**
 * REST resource for login page
 */
@Path("/login")
public class LoginResource
{
    private static final Logger LOG = Logger.getLogger(LoginResource.class);
    private static final String MSG_ERROR_FAILED_TO_INITIALIZE_LOGIN_SESSION = "Failed to initialize login session";
    private static final String MSG_INSTRUCTION_SCAN_QR_CODE = "Scan the QR code with the Ubiqu app";
    private static final String MSG_STATUS_CONNECTING = "Connecting...";
    private static final String MSG_STATUS_WAITING_FOR_SCAN = "Waiting for QR scan...";
    private static final String MSG_ERROR_CONNECTION = "Connection error";

    @Inject
    Template mPage;

    @Inject
    OAuthService mOauthService;

    @Inject
    OAuthWebSocketHandler mWebSocketHandler;

    /**
     * Display login page with QR code
     *
     * @param pName Optional name parameter
     * @return Rendered HTML page
     */
    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance getLoginPage(@QueryParam("name") String pName)
    {
        try
        {
            // Initialize OAuth session
            OAuthSession lSession = mOauthService.initializeSession();

            // Register session with WebSocket handler
            mWebSocketHandler.registerSession(lSession);

            LOG.infof("Login page rendered for session: %s", lSession.getSessionId());

            return mPage.data("name", pName)
                    .data("qrCode", lSession.getQrCodeBase64())
                    .data("deeplink", lSession.getDeeplink())
                    .data("sessionId", lSession.getSessionId())
                    .data("instructionText", MSG_INSTRUCTION_SCAN_QR_CODE)
                    .data("initialStatusText", MSG_STATUS_CONNECTING)
                    .data("waitingForScanText", MSG_STATUS_WAITING_FOR_SCAN)
                    .data("connectionErrorText", MSG_ERROR_CONNECTION);

        }
        catch (OAuthService.OAuthException pOAuthException)
        {
            LOG.error(MSG_ERROR_FAILED_TO_INITIALIZE_LOGIN_SESSION, pOAuthException);
            throw new RuntimeException(MSG_ERROR_FAILED_TO_INITIALIZE_LOGIN_SESSION, pOAuthException);
        }
    }
}
