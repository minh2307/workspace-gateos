import { describe, expect, it } from 'vitest';
import { mediaUrl } from './media';

describe('mediaUrl', () => {
  it('uses the explicit local placeholder for catalogue-only development media', () => {
    expect(mediaUrl('/media/dev/parks/dev-park-001.jpg')).toBe('/media/dev-placeholder.svg');
  });

  it('keeps absolute media URLs unchanged', () => {
    expect(mediaUrl('https://cdn.example.test/park.jpg')).toBe('https://cdn.example.test/park.jpg');
  });

  it('resolves uploaded API media against the backend origin', () => {
    expect(mediaUrl('/api/v1/media/park.jpg')).toBe('http://localhost:8080/api/v1/media/park.jpg');
  });

  it('returns undefined when no media path exists', () => {
    expect(mediaUrl(null)).toBeUndefined();
  });
});
