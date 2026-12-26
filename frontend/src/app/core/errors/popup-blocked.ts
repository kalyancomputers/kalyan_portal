export class PopupBlocked extends Error {
  override readonly message =
    'The browser blocked the new tab. Allow pop-ups for this portal and try again.';
}
