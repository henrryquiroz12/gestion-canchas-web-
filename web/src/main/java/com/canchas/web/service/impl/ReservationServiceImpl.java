package com.canchas.web.service.impl;

import com.canchas.web.dto.DashboardStatsDTO;
import com.canchas.web.dto.EffectiveOperatingHoursDTO;
import com.canchas.web.dto.ReservationRequestDTO;
import com.canchas.web.exception.*;
import com.canchas.web.model.*;
import com.canchas.web.repository.CourtBlockRepository;
import com.canchas.web.repository.CourtRepository;
import com.canchas.web.repository.ReservationRepository;
import com.canchas.web.service.BusinessConfigurationService;
import com.canchas.web.service.ReservationService;
import com.canchas.web.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Crea una reserva validando al cliente, el horario y el precio aplicable. */

@Service("reservationService")
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final CourtRepository courtRepository;
    private final com.canchas.web.service.ReservationSlotRules slotRules;
    private final UserService userService;
    private final BusinessConfigurationService businessConfigurationService;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<com.canchas.web.dto.ReservationSearchResultDTO> searchByClient(String criterion, String value) {
        var search = com.canchas.web.validation.ClientSearchCriteria.parse(criterion, value);
        if (search.value().isEmpty()) return List.of();
        var limit = PageRequest.of(0, 10);
        List<Reservation> matches;
        if ("NOMBRE".equals(search.criterion())) {
            matches = reservationRepository.searchByClientName(search.value(), limit);
        } else if (search.value().length() == 8) {
            matches = reservationRepository.searchByClientDni(search.value(), limit);
        } else {
            matches = reservationRepository.searchByClientDniPrefix(search.value(), limit);
        }
        return matches.stream().map(com.canchas.web.dto.ReservationSearchResultDTO::from).toList();
    }

/** Calcula las estadísticas de reservas e ingresos para el panel administrativo. */
    @Override
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Reservation create(ReservationRequestDTO dto, Long clientIdIfAdmin) {
        Long clientId = clientIdIfAdmin != null ? clientIdIfAdmin : dto.getClientId();
        User client = userService.findById(clientId);
        if (client.getRole() != User.Role.CLIENTE) {
            throw new OperationNotAllowedException("El usuario seleccionado no tiene rol CLIENTE");
        }

        Court court = courtRepository.findByIdForUpdate(dto.getCourtId())
                .orElseThrow(() -> new ResourceNotFoundException("Cancha no encontrada"));

        slotRules.validate(court, dto.getReservationDate(), dto.getStartTime(), null);

        BigDecimal basePrice = court.getHourlyRate();
        BigDecimal lightingSurcharge = businessConfigurationService.getLightingSurcharge(dto.getStartTime());

        Reservation reservation = new Reservation();
        reservation.setClient(client);
        reservation.setCourt(court);
        reservation.setReservationDate(dto.getReservationDate());
        reservation.setStartTime(dto.getStartTime());
        reservation.setEndTime(dto.getStartTime().plusHours(1));
        reservation.setPaymentMethod(dto.getPaymentMethod());
        reservation.setStatus(Reservation.ReservationStatus.PENDIENTE);
        reservation.setAppliedBasePrice(basePrice);
        reservation.setAppliedLightingSurcharge(lightingSurcharge);
        reservation.setTotalAmount(basePrice.add(lightingSurcharge));

        return reservationRepository.save(reservation);
    }
    /** Actualiza el estado de una reserva respetando las transiciones permitidas. */
    @Override
    @Transactional
    public Reservation changeStatus(Long id, Reservation.ReservationStatus newStatus) {
        Reservation reservation = findById(id);

        if (reservation.getStatus() == Reservation.ReservationStatus.CANCELADO && newStatus != Reservation.ReservationStatus.CANCELADO) {
            throw new InvalidReservationStatusException("No se puede cambiar el estado de un alquiler cancelado.");
        } else if (reservation.getStatus() == Reservation.ReservationStatus.COMPLETADO && newStatus != Reservation.ReservationStatus.COMPLETADO) {
            throw new InvalidReservationStatusException("No se puede cambiar el estado de un alquiler completado.");
        }

        reservation.setStatus(newStatus);
        return reservationRepository.save(reservation);
    }

    @Override
    public Reservation findById(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Alquiler no encontrado con id: " + id));
    }

    @Override
    public List<Reservation> findByClientId(Long clientId) {
        User client = userService.findById(clientId);
        return reservationRepository.findByClient(client);
    }

    @Override
    public Page<Reservation> findByClientIdPaginated(Long clientId, int page, int size) {
        int pageNumber = Math.max(0, page);
        int pageSize = size > 0 ? size : 15;
        return reservationRepository.findByClientIdPaginated(clientId, PageRequest.of(pageNumber, pageSize));
    }

    @Override
    public List<Reservation> findByDate(LocalDate date) {
        return reservationRepository.findByReservationDate(date);
    }

    @Override
    public List<Reservation> findAll() {
        return reservationRepository.findAll();
    }

    @Override
    public Page<Reservation> findAllPaginated(int page, int size) {
        int pageNumber = Math.max(0, page);
        int pageSize = size > 0 ? size : 15;
        return reservationRepository.findAllPaginated(PageRequest.of(pageNumber, pageSize));
    }
    /** Valida los datos y registra una nueva cuenta de cliente. */
    @Override
    public DashboardStatsDTO getDashboardStats() {
        DashboardStatsDTO stats = new DashboardStatsDTO();
        LocalDate today = LocalDate.now(clock);
        LocalDate startOfWeek = today.with(DayOfWeek.MONDAY);
        LocalDate endOfWeek = today.with(DayOfWeek.SUNDAY);
        var cancelled = Reservation.ReservationStatus.CANCELADO;

        stats.setWeeklyReservations(reservationRepository.countForDashboard(startOfWeek, endOfWeek, cancelled));
        BigDecimal weeklyRevenue = reservationRepository.sumForDashboard(startOfWeek, endOfWeek, cancelled);
        stats.setWeeklyRevenue(weeklyRevenue == null ? BigDecimal.ZERO : weeklyRevenue);

        List<BigDecimal> monthlySales = new ArrayList<>(Collections.nCopies(12, BigDecimal.ZERO));
        LocalDate startOfYear = today.withDayOfYear(1);
        for (Object[] total : reservationRepository.monthlyTotalsForDashboard(
                startOfYear, startOfYear.plusYears(1).minusDays(1), cancelled)) {
            monthlySales.set(((Number) total[0]).intValue() - 1, (BigDecimal) total[1]);
        }
        stats.setMonthlySales(monthlySales);

        Map<String, BigDecimal> salesByCourtType = new LinkedHashMap<>();
        for (Court.CourtType type : Court.CourtType.values()) {
            salesByCourtType.put(type.name(), BigDecimal.ZERO);
        }
        for (Object[] total : reservationRepository.courtTypeTotalsForDashboard(cancelled)) {
            salesByCourtType.put(((Court.CourtType) total[0]).name(), (BigDecimal) total[1]);
        }
        stats.setSalesByCourtType(salesByCourtType);
        return stats;
    }
}
