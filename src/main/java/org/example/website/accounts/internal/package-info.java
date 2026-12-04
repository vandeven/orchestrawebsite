/**
 * The implementation of the accounts component, in one package (SIM-7). Only what another package
 * needs is public; everything else is package-private.
 *
 * <ul>
 *   <li>Login and logout (LOG-1 to LOG-13): {@code LoginServiceImpl}, {@code LoginThrottle}, {@code
 *       SessionVisitorAccess}.
 *   <li>Password recovery (USR-16 to USR-23): {@code RecoveryServiceImpl}, {@code Pacer}.
 *   <li>Users, user management, My account and the master account (USR-1 to USR-15, ACC-1 to
 *       ACC-9): {@code UserServiceImpl}, {@code UserManagementImpl}, {@code AccountServiceImpl},
 *       {@code AdminContactsImpl}, {@code UserRules}, {@code MasterAccountSetup}, {@code
 *       MasterRules}, {@code MasterSetupTask}, {@code LocalMasterAccount}.
 *   <li>Passwords (LOG-16, LOG-18): {@code PasswordHasher}, {@code Argon2PasswordHasher}, {@code
 *       CommonPasswords}.
 *   <li>Tokens and fingerprints: {@code SessionTokens}, {@code Fingerprints}.
 *   <li>The settings (ARC-11): {@code AccountsConfig}.
 * </ul>
 *
 * The data and its in-memory and Firestore versions stay in {@code store}.
 */
package org.example.website.accounts.internal;
