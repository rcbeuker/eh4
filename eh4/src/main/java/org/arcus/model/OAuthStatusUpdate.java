package org.arcus.model;

/**
 * Represents a status update during OAuth flow
 */
public class OAuthStatusUpdate
{
    public static final String MSG_STATUS_CONNECTING = "Connecting...";
    public static final String MSG_STATUS_WAITING_FOR_SCAN = "Waiting for QR scan...";
    public static final String MSG_STATUS_AUTHENTICATING = "Authenticating...";

    public enum Status
    {
        CONNECTING,
        WAITING_FOR_SCAN,
        AUTHENTICATING,
        SUCCESS,
        ERROR
    }

    private final Status mStatus;
    private final String mMessage;

    public OAuthStatusUpdate(Status pStatus, String pMessage)
    {
        mStatus = pStatus;
        mMessage = pMessage;
    }

    public Status getStatus()
    {
        return mStatus;
    }

    public String getMessage()
    {
        return mMessage;
    }

    public String toWebSocketMessage()
    {
        return switch (mStatus)
        {
            case SUCCESS -> "SUCCESS:" + mMessage;
            case ERROR -> "ERROR:" + mMessage;
            default -> "STATUS:" + mMessage;
        };
    }

    public static OAuthStatusUpdate connecting()
    {
        return new OAuthStatusUpdate(Status.CONNECTING, MSG_STATUS_CONNECTING);
    }

    public static OAuthStatusUpdate waitingForScan()
    {
        return new OAuthStatusUpdate(Status.WAITING_FOR_SCAN, MSG_STATUS_WAITING_FOR_SCAN);
    }

    public static OAuthStatusUpdate authenticating()
    {
        return new OAuthStatusUpdate(Status.AUTHENTICATING, MSG_STATUS_AUTHENTICATING);
    }

    public static OAuthStatusUpdate success(String pMessage)
    {
        return new OAuthStatusUpdate(Status.SUCCESS, pMessage);
    }

    public static OAuthStatusUpdate error(String pMessage)
    {
        return new OAuthStatusUpdate(Status.ERROR, pMessage);
    }
}
