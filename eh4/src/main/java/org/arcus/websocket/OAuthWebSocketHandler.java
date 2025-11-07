package org.arcus.websocket;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import org.arcus.model.OAuthSession;
import org.arcus.model.OAuthStatusUpdate;
import org.arcus.service.OAuthService;
import org.jboss.logging.Logger;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * WebSocket endpoint for real-time OAuth status updates
 */
@ServerEndpoint("/oauth-status/{sessionId}")
@ApplicationScoped
public class OAuthWebSocketHandler
{
    private static final Logger LOG = Logger.getLogger(OAuthWebSocketHandler.class);
    private static final String MSG_ERROR_SESSION_NOT_FOUND = "Session not found";
    private static final String MSG_ERROR_CONNECTION_PREFIX = "Connection error: ";
    private static final String MSG_ERROR_AUTHENTICATION_FAILED_PREFIX = "Authentication failed: ";

    private final Map<String, Session> mWebsocketSessions = new ConcurrentHashMap<>();
    private final Map<String, OAuthSession> mOauthSessions = new ConcurrentHashMap<>();
    private final ExecutorService mExecutorService = Executors.newCachedThreadPool();

    @Inject
    OAuthService mOauthService;

    /**
     * Register an OAuth session for WebSocket communication
     *
     * @param pOauthSession The OAuth session to register
     */
    public void registerSession(OAuthSession pOauthSession)
    {
        mOauthSessions.put(pOauthSession.getSessionId(), pOauthSession);
        LOG.infof("OAuth session registered: %s", pOauthSession.getSessionId());
    }

    @OnOpen
    public void onOpen(Session pWebsocketSession, @PathParam("sessionId") String pSessionId)
    {
        mWebsocketSessions.put(pSessionId, pWebsocketSession);
        LOG.infof("WebSocket opened for session: %s", pSessionId);

        // Send initial status
        sendStatus(pSessionId, OAuthStatusUpdate.connecting());
    }

    @OnMessage
    public void onMessage(String pMessage, @PathParam("sessionId") String pSessionId)
    {
        LOG.infof("WebSocket message received for session %s: %s", pSessionId, pMessage);

        if ("START_POLLING".equals(pMessage))
        {
            startOAuthFlow(pSessionId);
        }
    }

    @OnClose
    public void onClose(Session pWebsocketSession, @PathParam("sessionId") String pSessionId)
    {
        mWebsocketSessions.remove(pSessionId);
        mOauthSessions.remove(pSessionId);
        LOG.infof("WebSocket closed for session: %s", pSessionId);
    }

    @OnError
    public void onError(Session pWebsocketSession, @PathParam("sessionId") String pSessionId, Throwable pThrowable)
    {
        LOG.errorf(pThrowable, "WebSocket error for session: %s", pSessionId);
        sendStatus(pSessionId, OAuthStatusUpdate.error(MSG_ERROR_CONNECTION_PREFIX + pThrowable.getMessage()));
    }

    /**
     * Start OAuth flow in background thread
     *
     * @param pSessionId Session ID
     */
    private void startOAuthFlow(String pSessionId)
    {
        OAuthSession lOauthSession = mOauthSessions.get(pSessionId);

        if (lOauthSession == null)
        {
            LOG.errorf("OAuth session not found: %s", pSessionId);
            sendStatus(pSessionId, OAuthStatusUpdate.error(MSG_ERROR_SESSION_NOT_FOUND));
            return;
        }

        sendStatus(pSessionId, OAuthStatusUpdate.waitingForScan());

        // Execute OAuth flow asynchronously
        mExecutorService.submit(() ->
        {
            try
            {
                mOauthService.completeOAuthFlow(pSessionId, lUpdate -> sendStatus(pSessionId, lUpdate));
            }
            catch (OAuthService.OAuthException lException)
            {
                LOG.errorf(lException, "OAuth flow failed for session: %s", pSessionId);
                sendStatus(pSessionId, OAuthStatusUpdate.error(MSG_ERROR_AUTHENTICATION_FAILED_PREFIX + lException.getMessage()));
            }
        });
    }

    /**
     * Send status update to WebSocket client
     *
     * @param pSessionId Session ID
     * @param pUpdate    Status update to send
     */
    private void sendStatus(String pSessionId, OAuthStatusUpdate pUpdate)
    {
        Session lWebsocketSession = mWebsocketSessions.get(pSessionId);

        if (lWebsocketSession != null && lWebsocketSession.isOpen())
        {
            try
            {
                lWebsocketSession.getAsyncRemote().sendText(pUpdate.toWebSocketMessage());
                LOG.debugf("Status sent to session %s: %s", pSessionId, pUpdate.getMessage());
            }
            catch (Exception lException)
            {
                LOG.errorf(lException, "Failed to send status to session: %s", pSessionId);
            }
        }
    }
}
