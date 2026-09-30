import axios from 'axios';

export const METABASE_URL = 'http://localhost:3001';

export const integrationService = {
  async metabaseAvailable(): Promise<boolean> {
    const response = await axios.get(`${METABASE_URL}/api/health`, { timeout: 5_000 });
    return response.status >= 200 && response.status < 300;
  },
};
