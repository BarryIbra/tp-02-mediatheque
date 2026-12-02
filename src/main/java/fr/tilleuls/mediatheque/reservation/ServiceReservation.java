package fr.tilleuls.mediatheque.reservation;

import fr.tilleuls.mediatheque.emprunt.EmpruntRepository;
import fr.tilleuls.mediatheque.model.Adherent;
import fr.tilleuls.mediatheque.model.Document;
import fr.tilleuls.mediatheque.model.Reservation;
import fr.tilleuls.mediatheque.model.StatutReservation;

import java.time.Clock;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Réservations de documents. Règles métier : docs/SPEC_RESERVATION.md
 */
public class ServiceReservation {

    private final ReservationRepository reservations;
    private final EmpruntRepository emprunts;
    private final Clock horloge;

    public ServiceReservation(ReservationRepository reservations, EmpruntRepository emprunts, Clock horloge) {
        this.reservations = reservations;
        this.emprunts = emprunts;
        this.horloge = horloge;
    }

    /**
     * US 1 : un adhérent réserve un document.
     *
     * @throws ReservationRefuseeException si la réservation n'est pas possible
     */
    public Reservation reserver(Adherent adherent, Document document) {
        if (!emprunts.estEmprunte(document.code())) {
            throw new ReservationRefuseeException("Le document " + document.code()
                    + " n'est pas emprunté et ne peut pas être réservé");
        }

        boolean dejaReserve = reservations.duDocument(document.code()).stream()
                .anyMatch(reservation -> reservation.adherent().numero().equals(adherent.numero())
                        && reservation.statut() == StatutReservation.EN_ATTENTE);
        if (dejaReserve) {
            throw new ReservationRefuseeException("L'adhérent " + adherent.numero()
                    + " a déjà réservé le document " + document.code());
        }

        long reservationsEnCours = reservations.deLAdherent(adherent.numero()).stream()
                .filter(reservation -> reservation.statut() == StatutReservation.EN_ATTENTE)
                .count();
        int maximum = adherent.categorie() == fr.tilleuls.mediatheque.model.Categorie.ENFANT ? 1 : 3;
        if (reservationsEnCours >= maximum) {
            throw new ReservationRefuseeException("Quota atteint pour l'adhérent "
                    + adherent.numero() + " (" + maximum + " réservations maximum)");
        }

        Reservation reservation = new Reservation(adherent, document,
                LocalDate.now(horloge));
        reservations.enregistrer(reservation);
        return reservation;
    }

    /**
     * US 2 : le document vient d'être rendu à l'accueil.
     *
     * @return la réservation mise à disposition, ou vide si personne n'attendait ce document
     */
    public Optional<Reservation> documentRendu(Document document) {
        Optional<Reservation> plusAncienne = reservations.duDocument(document.code()).stream()
                .filter(reservation -> reservation.statut() == StatutReservation.EN_ATTENTE)
                .min(java.util.Comparator.comparing(Reservation::dateReservation)
                        .thenComparing(reservation -> reservations.duDocument(document.code()).indexOf(reservation)));

        if (plusAncienne.isEmpty()) {
            return Optional.empty();
        }

        Reservation reservation = plusAncienne.get();
        reservation.mettreADisposition(dateLimiteRetrait(LocalDate.now(horloge)));
        return Optional.of(reservation);
    }

    /**
     * US 3 : traitement lancé chaque matin par l'accueil.
     *
     * @return les réservations qui viennent d'expirer
     */
    public List<Reservation> expirerReservations() {
        LocalDate aujourdHui = LocalDate.now(horloge);
        List<Reservation> expirees = new ArrayList<>();

        for (Reservation reservation : reservations.toutes()) {
            if (reservation.statut() == StatutReservation.DISPONIBLE
                    && reservation.dateLimiteRetrait() != null
                    && aujourdHui.isAfter(reservation.dateLimiteRetrait())) {
                reservation.expirer();
                expirees.add(reservation);

                reservations.duDocument(reservation.document().code()).stream()
                        .filter(suivante -> suivante.statut() == StatutReservation.EN_ATTENTE)
                        .min(java.util.Comparator.comparing(Reservation::dateReservation)
                                .thenComparing(suivante -> reservations.duDocument(reservation.document().code()).indexOf(suivante)))
                        .ifPresent(suivante -> suivante.mettreADisposition(dateLimiteRetrait(aujourdHui)));
            }
        }

        return List.copyOf(expirees);
    }

    public static LocalDate dateLimiteRetrait(LocalDate jour) {
        LocalDate limite = jour.plusDays(3);
        if (limite.getDayOfWeek() == DayOfWeek.SUNDAY
                || limite.getDayOfWeek() == DayOfWeek.MONDAY) {
            return limite.with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.TUESDAY));
        }
        return limite;
    }
}
