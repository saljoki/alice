/**
 * A user's rights over their data: export, deletion and retention. Every module that stores personal data implements
 * {@link app.alice.common.PersonalData}, so nothing is forgotten when a table is added. No module may depend on this
 * one, because it depends on {@code account} and {@code identity}.
 */
package app.alice.privacy;
