import { FieldTitle, ScreenFrame } from '../components/Ui';

export function PrivacyScreen({ onBack }: { onBack: () => void }) {
  return (
    <ScreenFrame
      field={
        <FieldTitle onBack={onBack} size={22}>
          What this app does with health data
        </FieldTitle>
      }
      page={
        <div className="space-y-4 pt-5 text-[15px] leading-relaxed text-[var(--color-soft)]">
          <p>
            Walk Simulator writes made-up steps, distance, heart rate and exercise sessions to
            Health Connect on Android (or this browser&apos;s local storage in the web view), so
            you can test your own apps without exercising.
          </p>
          <p>Every record is marked as a manual entry from Walk Simulator.</p>
          <p>
            The arrival check reads steps, heart rate, distance and workouts from every app, but
            only if you allow it, and only while that screen is open. It shows them on the screen
            and doesn&apos;t save them.
          </p>
          <p>
            The app sends nothing over the network, so your data stays on your device.
          </p>
          <p>Don&apos;t use it for rewards, step challenges or insurance.</p>
        </div>
      }
    />
  );
}
