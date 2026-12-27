export type ClimateMonth = {
  month: number;
  meanCloud: number | null;
  validDays: number;
  expectedDays: number;
};

export type ClimateYear = {
  year: number;
  months: ClimateMonth[];
};

export function aggregateClimate(year: number, daily: {time: unknown[]; cloud_cover_mean: unknown[]}): ClimateYear {
  if (!Array.isArray(daily?.time) || !Array.isArray(daily?.cloud_cover_mean)) {
    throw new Error('Invalid archive response');
  }
  const expected = Array.from({length: 12}, (_, i) => new Date(Date.UTC(year, i + 1, 0)).getUTCDate());
  const samples = expected.map(() => new Map<number, number>());
  daily.time.forEach((date, i) => {
    if (typeof date !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(date) || +date.slice(0, 4) !== year) return;
    const month = +date.slice(5, 7) - 1;
    const day = +date.slice(8, 10);
    const cloud = daily.cloud_cover_mean[i];
    if (month < 0 || month >= 12 || day < 1 || day > expected[month] ||
        typeof cloud !== 'number' || !Number.isFinite(cloud) || cloud < 0 || cloud > 100) return;
    samples[month].set(day, cloud);
  });
  return {
    year,
    months: samples.map((days, i) => ({
      month: i + 1,
      meanCloud: days.size ? [...days.values()].reduce((sum, cloud) => sum + cloud, 0) / days.size : null,
      validDays: days.size,
      expectedDays: expected[i],
    })),
  };
}
