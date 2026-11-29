import crypto from 'crypto';
import {
  IntegrationId,
  NotificationChannelType,
  ScheduledNotificationRecord,
} from './types';

const MAX_NOTIFICATIONS = 80;
const VALID_CHANNELS: NotificationChannelType[] = ['reminders', 'alerts', 'assistant'];

export class NotificationsCenter {
  private readonly items: ScheduledNotificationRecord[] = [];

  scheduleNotification(input: {
    title: string;
    message: string;
    channel?: NotificationChannelType;
    scheduledForIso?: string;
    sourceIntegration?: IntegrationId | 'system';
  }): ScheduledNotificationRecord {
    const channel: NotificationChannelType =
      input.channel && VALID_CHANNELS.includes(input.channel) ? input.channel : 'reminders';
    const scheduledIso =
      input.scheduledForIso && !Number.isNaN(Date.parse(input.scheduledForIso))
        ? new Date(input.scheduledForIso).toISOString()
        : new Date(Date.now() + 15 * 60_000).toISOString();

    const record: ScheduledNotificationRecord = {
      id: `notif-${crypto.randomUUID()}`,
      channel,
      title: input.title.trim().slice(0, 100),
      message: input.message.trim().slice(0, 260),
      scheduledForIso: scheduledIso,
      sourceIntegration: input.sourceIntegration || 'android_notifications',
      status: 'scheduled',
      foregroundServiceChannelProtected: true,
      createdAt: new Date().toISOString(),
    };

    this.items.unshift(record);
    if (this.items.length > MAX_NOTIFICATIONS) {
      this.items.length = MAX_NOTIFICATIONS;
    }

    return { ...record };
  }

  updateStatus(
    id: string,
    status: 'acknowledged' | 'cancelled'
  ): ScheduledNotificationRecord | undefined {
    const found = this.items.find((n) => n.id === id);
    if (!found) return undefined;
    found.status = status;
    return { ...found };
  }

  listNotifications(): ScheduledNotificationRecord[] {
    return this.items.map((n) => ({ ...n }));
  }
}
