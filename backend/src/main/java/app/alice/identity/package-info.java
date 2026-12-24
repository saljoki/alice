/**
 * Who a user is: email address and sign-in. The only module that uses the {@code identity} schema.
 *
 * <p>Other modules know a user by internal ID only. This package must never offer them an email address. If
 * something has to be emailed, another module asks this one to send it to an internal ID.
 */
package app.alice.identity;
