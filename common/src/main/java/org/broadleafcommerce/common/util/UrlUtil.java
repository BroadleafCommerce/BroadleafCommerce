/*-
 * #%L
 * BroadleafCommerce Common Libraries
 * %%
 * Copyright (C) 2009 - 2026 Broadleaf Commerce
 * %%
 * Licensed under the Broadleaf Fair Use License Agreement, Version 1.0
 * (the "Fair Use License" located  at http://license.broadleafcommerce.org/fair_use_license-1.0.txt)
 * unless the restrictions on use therein are violated and require payment to Broadleaf in which case
 * the Broadleaf End User License Agreement (EULA), Version 1.1
 * (the "Commercial License" located at http://license.broadleafcommerce.org/commercial_license-1.1.txt)
 * shall apply.
 * 
 * Alternatively, the Commercial License may be replaced with a mutually agreed upon license (the "Custom License")
 * between you and Broadleaf Commerce. You may not use this file except in compliance with the applicable license.
 * #L%
 */
package org.broadleafcommerce.common.util;

import org.apache.commons.lang.StringUtils;
import org.owasp.esapi.ESAPI;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;

import javax.servlet.http.HttpServletRequest;

public class UrlUtil {

    protected static final String VALID_SCHEME_CHARS =
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789+.-";

    public static String generateUrlKey(String toConvert) {
        if (toConvert != null) {
            toConvert = toConvert.replaceAll(" ", "-");
            if (toConvert.matches(".*?\\W.*?")) {
                //remove all non-word characters
                String result = toConvert.replaceAll("[^\\w-]+", "");
                //uncapitalizes the first letter of the url key
                return StringUtils.uncapitalize(result);
            } else {
                return StringUtils.uncapitalize(toConvert);
            }
        }
        return toConvert;
    }

    /**
     * If the url does not include "//" then the system will ensure that the
     * application context is added to the start of the URL.
     *
     * @param url
     * @return
     */
    public static String fixRedirectUrl(String contextPath, String url) {
        if (url.indexOf("//") < 0) {

            if (contextPath != null && (!"".equals(contextPath))) {
                if (!url.startsWith("/")) {
                    url = "/" + url;
                }
                if (!url.startsWith(contextPath)) {
                    url = contextPath + url;
                }
            }
        }
        return url;

    }

    /**
     * Returns validated URL. Validation is done by
     * @see org.owasp.esapi.Validator#isValidRedirectLocation(String, String, boolean),
     * which only works on relative URLs.
     *
     * Throws an IOExcption if isValidRedirectLocation is false.
     *
     * @param url
     * @param request
     * @throws IOException
     */
    public static void validateUrl(String url, HttpServletRequest request) throws IOException {
        String serverName = request.getServerName();
        String port = ":" + request.getServerPort();
        String scheme = request.getScheme() + "://";
        String relativeUrl = url.replace(scheme, "").replace(serverName, "").replace(port, "");

        if (!"/".equals(relativeUrl) && !ESAPI.validator().isValidRedirectLocation("Redirect", relativeUrl, false)) {
            throw new IOException("Redirect failed");
        }
    }

    /**
     * Returns <tt>true</tt> if the given url can only resolve to the current host, so it is safe to
     * redirect to when it came from the request (e.g. a {@code successUrl} or {@code failureUrl}
     * parameter).
     * <p>
     * A safe url is a path ({@code /account}) or a relative path without a scheme ({@code account}).
     * Rejected: absolute urls ({@code https://host}), protocol-relative urls ({@code //host}),
     * backslashes ({@code /\host}, which browsers treat like {@code //host}), control characters and
     * surrounding whitespace (which browsers strip), each also when percent-encoded.
     *
     * @param url the url to check
     * @return true if the url is a local path
     */
    public static boolean isLocalRedirectUrl(String url) {
        if (StringUtils.isEmpty(url)) {
            return false;
        }
        String decoded = percentDecode(url);
        if (decoded == null || decoded.isEmpty() || !decoded.equals(decoded.trim())) {
            return false;
        }
        for (int i = 0; i < decoded.length(); i++) {
            char c = decoded.charAt(i);
            if (c < 0x20 || c == 0x7f || c == '\\') {
                return false;
            }
        }
        if (decoded.startsWith("/")) {
            return !decoded.startsWith("//");
        }
        // relative path: must not carry a scheme (anything before the first '/', '?' or '#')
        int end = StringUtils.indexOfAny(decoded, new char[] {'/', '?', '#'});
        String firstSegment = end < 0 ? decoded : decoded.substring(0, end);
        return firstSegment.indexOf(':') < 0;
    }

    /**
     * Returns <tt>true</tt> if the url is an absolute http(s) url whose host is the host of the
     * current request.
     *
     * @param url     the url to check
     * @param request the current request
     * @return true if the url points back to the current host
     */
    public static boolean isSameHostUrl(String url, HttpServletRequest request) {
        if (StringUtils.isEmpty(url) || request == null) {
            return false;
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && StringUtils.equalsIgnoreCase(uri.getHost(), request.getServerName());
        } catch (URISyntaxException e) {
            return false;
        }
    }

    /**
     * Percent-decodes the url until it no longer changes (to catch double encoding), leaving
     * {@code +} as is. Returns null if the url is not validly encoded.
     */
    protected static String percentDecode(String url) {
        String decoded = url;
        for (int i = 0; i < 5; i++) {
            String next;
            try {
                next = URLDecoder.decode(decoded.replace("+", "%2B"), "UTF-8");
            } catch (IllegalArgumentException | UnsupportedEncodingException e) {
                return null;
            }
            if (next.equals(decoded)) {
                return decoded;
            }
            decoded = next;
        }
        // still changing after several passes: treat as hostile
        return null;
    }

    /**
     * Returns <tt>true</tt> if our current URL is absolute,
     * <tt>false</tt> otherwise.
     *
     * @param url the url to check out
     * @return true if the url is absolute
     */
    public static boolean isAbsoluteUrl(String url) {
        // a null URL is not absolute, by our definition
        if (url == null)
        {
            return false;
        }

        // do a fast, simple check first
        int colonPos;
        if ((colonPos = url.indexOf(':')) == -1)
        {
            return false;
        }

        // if we DO have a colon, make sure that every character
        // leading up to it is a valid scheme character
        for (int i = 0; i < colonPos; i++)
        {
            if (VALID_SCHEME_CHARS.indexOf(url.charAt(i)) == -1)
            {
                return false;
            }
        }
        // if so, we've got an absolute url
        return true;
    }

}
