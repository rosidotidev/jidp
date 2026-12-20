import { fromList, toList } from './lists';

describe('lists', () => {
  it('reads comma-separated values', () => {
    expect(toList('openid, profile,,api.read')).toEqual(['openid', 'profile', 'api.read']);
    expect(toList(null)).toEqual([]);
  });

  it('writes comma-separated values', () => {
    expect(fromList(['authorization_code', ' refresh_token ', ''])).toBe('authorization_code,refresh_token');
  });
});
