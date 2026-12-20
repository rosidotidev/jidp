/** jidp stores lists as comma-separated strings (e.g. "openid,profile"); the UI edits them as arrays. */
export function toList(value: string | null | undefined): string[] {
  return (value ?? '')
    .split(',')
    .map((item) => item.trim())
    .filter((item) => item.length > 0);
}

export function fromList(items: string[]): string {
  return items.map((item) => item.trim()).filter((item) => item.length > 0).join(',');
}
