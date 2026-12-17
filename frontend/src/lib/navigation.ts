/**
 * Leaves the app with a full page load. Used after the account is deleted: the server has already cleared the
 * login cookie, and the reload drops everything the app kept in memory.
 */
export function leaveToHome() {
  window.location.assign('/');
}