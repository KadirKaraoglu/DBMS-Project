package com.dbmsproject.airline_reservation_system.service.impl;

import java.time.Clock;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;
import com.dbmsproject.airline_reservation_system.entities.EmailNotification;
import com.dbmsproject.airline_reservation_system.entities.EmailType;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.repository.IEmailNotificationRepository;
import com.dbmsproject.airline_reservation_system.service.IEmailService;

import jakarta.mail.internet.MimeMessage;

/**
 * Booking emails over Gmail SMTP. Every email is an email_notification row: QUEUED when the booking
 * changes, then SENT or FAILED. No retries. With app.mail.enabled=false the email is written to the
 * log and counted as SENT.
 */
@Service
public class EmailServiceImpl implements IEmailService {

	private static final Logger log = LoggerFactory.getLogger(EmailServiceImpl.class);

	/** Published after the row is saved; handled after commit. */
	public record EmailQueued(Long notificationId) {
	}

	private final IEmailNotificationRepository notificationRepository;
	private final ApplicationEventPublisher events;
	private final EmailContentBuilder contentBuilder;
	private final ObjectProvider<JavaMailSender> mailSender;
	private final AppProperties props;
	private final Clock clock;

	@Autowired
	public EmailServiceImpl(IEmailNotificationRepository notificationRepository, ApplicationEventPublisher events,
			EmailContentBuilder contentBuilder, ObjectProvider<JavaMailSender> mailSender, AppProperties props,
			Clock clock) {
		this.notificationRepository = notificationRepository;
		this.events = events;
		this.contentBuilder = contentBuilder;
		this.mailSender = mailSender;
		this.props = props;
		this.clock = clock;
	}

	@Override
	public void queue(Reservation reservation, EmailType type) {
		EmailNotification n = new EmailNotification();
		n.setEmailType(type);
		n.setDeliveryStatus(DeliveryStatus.QUEUED);
		// Every email goes to the account holder
		n.setRecipientEmail(reservation.getUser().getEmail());
		n.setReservation(reservation);
		notificationRepository.save(n);
		events.publishEvent(new EmailQueued(n.getNotificationId()));
	}

	// Runs on another thread after the booking's transaction has committed
	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void send(EmailQueued event) {
		Optional<EmailNotification> optional = notificationRepository.findById(event.notificationId());
		if (optional.isEmpty()) {
			return;
		}
		EmailNotification n = optional.get();
		try {
			EmailContentBuilder.Content content = contentBuilder.build(n.getEmailType(), n.getReservation());
			if (!props.mail().enabled()) {
				log.info("Email (sending is off) to {}: {}\n{}", n.getRecipientEmail(), content.subject(),
						content.html());
			} else {
				MimeMessage message = mailSender.getObject().createMimeMessage();
				MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
				helper.setFrom(props.mail().from(), props.airlineName());
				helper.setTo(n.getRecipientEmail());
				helper.setSubject(content.subject());
				helper.setText(content.html(), true);
				mailSender.getObject().send(message);
			}
			n.setDeliveryStatus(DeliveryStatus.SENT);
			n.setSentAt(TimeConfig.now(clock));
		} catch (Exception ex) {
			// The booking is already saved; the admin sees the failed email on the dashboard
			log.warn("Email {} to {} failed: {}", n.getNotificationId(), n.getRecipientEmail(), ex.getMessage());
			n.setDeliveryStatus(DeliveryStatus.FAILED);
		}
	}
}
