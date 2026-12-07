import type { UsageMetric } from '../../types/api';

interface UsageMetricSwitchProps {
  value: UsageMetric;
  onChange: (metric: UsageMetric) => void;
  includeRate?: boolean;
  includeHoursPerDay?: boolean;
}

export default function UsageMetricSwitch({
  value,
  onChange,
  includeRate = false,
  includeHoursPerDay = false,
}: UsageMetricSwitchProps) {
  const options: { value: UsageMetric; label: string }[] = [
    { value: 'chargingKw', label: 'Charging kW' },
    { value: 'inUse', label: 'Chargers in use' },
    ...(includeHoursPerDay
      ? [{ value: 'chargingHoursPerDay' as const, label: 'Hrs / Day' }]
      : []),
    ...(includeRate ? [{ value: 'usageRate' as const, label: 'Utilization %' }] : []),
  ];

  return (
    <div
      className="flex rounded-lg bg-slate-950/70 p-1 border border-white/10"
      role="group"
      aria-label="Usage metric"
    >
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          aria-pressed={value === option.value}
          onClick={() => onChange(option.value)}
          className={`px-3 py-1.5 rounded-md text-xs font-bold transition-colors ${
            value === option.value
              ? 'bg-emerald-400 text-slate-950'
              : 'text-neutral-400 hover:text-white hover:bg-white/10'
          }`}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
