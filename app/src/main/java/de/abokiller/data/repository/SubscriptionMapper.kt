package de.abokiller.data.repository

import de.abokiller.data.local.entity.ReminderOffsetEntity
import de.abokiller.data.local.entity.SubscriptionEntity
import de.abokiller.data.local.entity.SubscriptionWithReminders
import de.abokiller.domain.model.Subscription

/**
 * Konvertiert zwischen Room-Entities (`subscriptions` + `reminder_offsets`)
 * und dem reinen Domänenmodell [Subscription].
 */
object SubscriptionMapper {

    fun toDomain(
        entity: SubscriptionEntity,
        reminders: List<ReminderOffsetEntity>,
    ): Subscription = Subscription(
        id = entity.id,
        uuid = entity.uuid,
        name = entity.name,
        provider = entity.provider,
        category = entity.category,
        priceCents = entity.priceCents,
        currencyCode = entity.currencyCode,
        billingInterval = entity.billingInterval,
        customIntervalLabel = entity.customIntervalLabel,
        status = entity.status,
        startDate = entity.startDate,
        nextPaymentDate = entity.nextPaymentDate,
        cancellationDeadline = entity.cancellationDeadline,
        contractEndDate = entity.contractEndDate,
        noticePeriodText = entity.noticePeriodText,
        autoRenew = entity.autoRenew,
        reminderDaysBefore = reminders
            .asSequence()
            .filter { it.isEnabled }
            .map { it.daysBefore }
            .distinct()
            .sortedDescending()
            .toList(),
        reminderHour = entity.reminderHour,
        reminderMinute = entity.reminderMinute,
        cancellationUrl = entity.cancellationUrl,
        notes = entity.notes,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt,
        statusChangedAt = entity.statusChangedAt,
        isTrial = entity.isTrial,
        customerNumber = entity.customerNumber,
        cancellationEmail = entity.cancellationEmail,
        isMonthlyCancellable = entity.isMonthlyCancellable,
    )

    fun toEntity(
        subscription: Subscription,
        resolvedUuid: String = subscription.uuid,
    ): SubscriptionEntity = SubscriptionEntity(
        id = subscription.id,
        uuid = resolvedUuid,
        name = subscription.name,
        provider = subscription.provider,
        category = subscription.category,
        priceCents = subscription.priceCents,
        currencyCode = subscription.currencyCode,
        billingInterval = subscription.billingInterval,
        customIntervalLabel = subscription.customIntervalLabel,
        status = subscription.status,
        startDate = subscription.startDate,
        nextPaymentDate = subscription.nextPaymentDate,
        cancellationDeadline = subscription.cancellationDeadline,
        contractEndDate = subscription.contractEndDate,
        noticePeriodText = subscription.noticePeriodText,
        autoRenew = subscription.autoRenew,
        reminderHour = subscription.reminderHour,
        reminderMinute = subscription.reminderMinute,
        cancellationUrl = subscription.cancellationUrl,
        notes = subscription.notes,
        createdAt = subscription.createdAt,
        updatedAt = subscription.updatedAt,
        statusChangedAt = subscription.statusChangedAt,
        isTrial = subscription.isTrial,
        customerNumber = subscription.customerNumber,
        cancellationEmail = subscription.cancellationEmail,
        isMonthlyCancellable = subscription.isMonthlyCancellable,
    )
}

fun SubscriptionWithReminders.toDomain(): Subscription =
    SubscriptionMapper.toDomain(subscription, reminders)
