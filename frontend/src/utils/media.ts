import { API_BASE_URL } from '../constants';

const DEV_MEDIA_PREFIX = '/media/dev/';
const DEV_MEDIA_PLACEHOLDER = '/media/dev-placeholder.svg';

export function mediaUrl(path?: string | null): string | undefined {
  if (!path) return undefined;
  // Development seed rows intentionally contain catalogue-only media paths.
  // Render an explicit local placeholder instead of issuing noisy unauthorized
  // requests for files that are not included in the repository.
  if (path.startsWith(DEV_MEDIA_PREFIX)) return DEV_MEDIA_PLACEHOLDER;
  if (/^https?:\/\//i.test(path)) return path;
  const origin = API_BASE_URL.replace(/\/api\/v1\/?$/, '');
  return `${origin}${path.startsWith('/') ? path : `/${path}`}`;
}
