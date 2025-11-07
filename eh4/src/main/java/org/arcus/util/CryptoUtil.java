package org.arcus.util;

import jakarta.enterprise.context.ApplicationScoped;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Utility class for cryptographic operations
 */
@ApplicationScoped
public class CryptoUtil
{
    private static final String ALGORITHM_RSA = "RSA";
    private static final int RSA_KEY_SIZE_BITS = 2048;
    private static final int PEM_LINE_LENGTH = 64;
    private static final int HEX_RADIX = 16;
    private static final int HEX_CHARS_PER_BYTE = 2;
    private static final int HEX_BITS_PER_CHAR = 4;
    private static final String HEX_FORMAT = "%02x";

    /**
     * Generate an RSA key pair with 2048-bit key size
     *
     * @return Generated key pair
     * @throws NoSuchAlgorithmException If RSA algorithm is not available
     */
    public KeyPair generateRsaKeyPair() throws NoSuchAlgorithmException
    {
        KeyPairGenerator lKpg = KeyPairGenerator.getInstance(ALGORITHM_RSA);
        lKpg.initialize(RSA_KEY_SIZE_BITS);
        return lKpg.generateKeyPair();
    }

    /**
     * Convert key bytes to PEM format
     *
     * @param pType Key type (e.g., "PRIVATE KEY", "PUBLIC KEY")
     * @param pDer  DER-encoded key bytes
     * @return PEM-formatted string
     */
    public String toPem(String pType, byte[] pDer)
    {
        String lBase64 = Base64.getMimeEncoder(PEM_LINE_LENGTH, "\n".getBytes()).encodeToString(pDer);
        return "-----BEGIN " + pType + "-----\n" + lBase64 + "\n-----END " + pType + "-----";
    }

    /**
     * Convert hex string to bytes
     *
     * @param pHex Hexadecimal string
     * @return Byte array
     */
    public byte[] hexToBytes(String pHex)
    {
        int lLen = pHex.length();
        byte[] lOut = new byte[lLen / HEX_CHARS_PER_BYTE];

        for (int i = 0; i < lLen; i += HEX_CHARS_PER_BYTE)
        {
            lOut[i / HEX_CHARS_PER_BYTE] = (byte) ((Character.digit(pHex.charAt(i), HEX_RADIX) << HEX_BITS_PER_CHAR)
                    + Character.digit(pHex.charAt(i + 1), HEX_RADIX));
        }

        return lOut;
    }

    /**
     * Convert bytes to hex string
     *
     * @param pBytes Byte array
     * @return Hexadecimal string
     */
    public String bytesToHex(byte[] pBytes)
    {
        StringBuilder lSb = new StringBuilder(pBytes.length * HEX_CHARS_PER_BYTE);

        for (byte b : pBytes)
        {
            lSb.append(String.format(HEX_FORMAT, b));
        }

        return lSb.toString();
    }
}
