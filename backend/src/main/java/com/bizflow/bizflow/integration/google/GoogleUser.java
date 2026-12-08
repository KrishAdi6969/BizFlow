package com.bizflow.bizflow.integration.google;

/**
 * Identity taken from a verified Google ID token.
 *
 * @param sub        Google's stable account id; never changes, unlike the email
 * @param email      verified email address
 * @param givenName  first name, may be {@code null}
 * @param familyName   last name, may be {@code null}
 * @param hostedDomain the {@code hd} claim: the Google Workspace domain hosting the account, {@code null} otherwise
 */
public record GoogleUser(String sub, String email, String givenName, String familyName, String hostedDomain) {}
