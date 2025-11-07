package org.arcus.model;

import java.security.interfaces.RSAPrivateKey;

/**
 * Represents an OAuth session with QR code and authentication state
 */
public class OAuthSession
{
    private final String mSessionId;
    private final String mQrCodeBase64;
    private final String mDeeplink;
    private final String mAuthUuid;
    private final RSAPrivateKey mPrivateKey;

    public OAuthSession(String pSessionId, String pQrCodeBase64, String pDeeplink,
                        String pAuthUuid, RSAPrivateKey pPrivateKey)
    {
        mSessionId = pSessionId;
        mQrCodeBase64 = pQrCodeBase64;
        mDeeplink = pDeeplink;
        mAuthUuid = pAuthUuid;
        mPrivateKey = pPrivateKey;
    }

    public String getSessionId()
    {
        return mSessionId;
    }

    public String getQrCodeBase64()
    {
        return mQrCodeBase64;
    }

    public String getDeeplink()
    {
        return mDeeplink;
    }

    public String getAuthUuid()
    {
        return mAuthUuid;
    }

    public RSAPrivateKey getPrivateKey()
    {
        return mPrivateKey;
    }
}
