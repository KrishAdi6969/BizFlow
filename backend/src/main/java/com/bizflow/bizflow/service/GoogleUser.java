package com.bizflow.bizflow.service;

/**
 * Identity taken from a verified Google ID token.
 *
 * @param sub        Google's stable account id; never changes, unlike the email
 * @param email      verified email address
 * @param givenName  first name, may be {@code null}
 * @param familyName last name, may be {@code null}
 */
public record GoogleUser(String sub, String email, String givenName, String familyName) {}
