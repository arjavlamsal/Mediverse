package com.mediverse.controller;

import com.mediverse.dto.AppointmentBookingDTO;
import com.mediverse.entity.Appointment;
import com.mediverse.entity.Department;
import com.mediverse.entity.Doctor;
import com.mediverse.entity.Patient;
import com.mediverse.entity.User;
import com.mediverse.repository.AppointmentRepository;
import com.mediverse.repository.DepartmentRepository;
import com.mediverse.repository.DoctorRepository;
import com.mediverse.repository.PatientRepository;
import com.mediverse.service.AppointmentService;
import com.mediverse.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/patient")
public class PatientController {

    @Autowired
    private UserService userService;

    @Autowired
    private AppointmentRepository appointmentRepository;
    
    @Autowired
    private AppointmentService appointmentService;
    
    @Autowired
    private DoctorRepository doctorRepository;
    
    @Autowired
    private DepartmentRepository departmentRepository;
    
    @Autowired
    private PatientRepository patientRepository;

    @GetMapping("/dashboard")
    public String dashboard(Model model, Authentication authentication) {
        String email = authentication.getName();
        Optional<User> userOptional = userService.findByEmail(email);
        
        if (userOptional.isEmpty() || !userOptional.get().getRole().name().equals("PATIENT")) {
            return "redirect:/login?error=unauthorized";
        }

        User currentUser = userOptional.get();

        // Get the patient entity first
        Optional<Patient> patientOptional = patientRepository.findByUserId(currentUser.getId());
        if (patientOptional.isEmpty()) {
            return "redirect:/login?error=patient_not_found";
        }
        
        Patient patient = patientOptional.get();
        List<Appointment> patientAppointments = appointmentRepository.findByPatientIdOrderByDateDesc(patient.getId());
        
        model.addAttribute("user", currentUser);
        model.addAttribute("appointments", patientAppointments);
        model.addAttribute("totalAppointments", patientAppointments.size());
        
        return "patient/dashboard";
    }
    
    @GetMapping("/appointments")
    public String appointments(Model model, Authentication authentication) {
        String email = authentication.getName();
        Optional<User> userOptional = userService.findByEmail(email);
        
        if (userOptional.isEmpty() || !userOptional.get().getRole().name().equals("PATIENT")) {
            return "redirect:/login?error=unauthorized";
        }

        User currentUser = userOptional.get();
        
        // Get the patient entity first
        Optional<Patient> patientOptional = patientRepository.findByUserId(currentUser.getId());
        if (patientOptional.isEmpty()) {
            return "redirect:/login?error=patient_not_found";
        }
        
        Patient patient = patientOptional.get();
        List<Appointment> patientAppointments = appointmentRepository.findByPatientIdOrderByDateDesc(patient.getId());
        
        model.addAttribute("user", currentUser);
        model.addAttribute("appointments", patientAppointments);
        
        return "patient/appointments";
    }
    
    @GetMapping("/book-appointment")
    public String bookAppointment(Model model, Authentication authentication) {
        String email = authentication.getName();
        Optional<User> userOptional = userService.findByEmail(email);
        
        if (userOptional.isEmpty() || !userOptional.get().getRole().name().equals("PATIENT")) {
            return "redirect:/login?error=unauthorized";
        }

        User currentUser = userOptional.get();
        List<Department> departments = departmentRepository.findAll();
        List<Doctor> doctors = doctorRepository.findAll();
        
        model.addAttribute("user", currentUser);
        model.addAttribute("departments", departments);
        model.addAttribute("doctors", doctors);
        model.addAttribute("appointmentBooking", new AppointmentBookingDTO());
        
        return "patient/book-appointment";
    }
    
    @PostMapping("/book-appointment")
    public String processBookAppointment(@Valid @ModelAttribute("appointmentBooking") AppointmentBookingDTO bookingDTO,
                                       BindingResult bindingResult,
                                       Authentication authentication,
                                       Model model,
                                       RedirectAttributes redirectAttributes) {
        String email = authentication.getName();
        Optional<User> userOptional = userService.findByEmail(email);
        
        if (userOptional.isEmpty() || !userOptional.get().getRole().name().equals("PATIENT")) {
            return "redirect:/login?error=unauthorized";
        }

        User currentUser = userOptional.get();
        
        if (bindingResult.hasErrors()) {
            List<Department> departments = departmentRepository.findAll();
            List<Doctor> doctors = doctorRepository.findAll();
            
            model.addAttribute("user", currentUser);
            model.addAttribute("departments", departments);
            model.addAttribute("doctors", doctors);
            return "patient/book-appointment";
        }
        
        try {
            Appointment appointment = appointmentService.bookAppointment(bookingDTO, currentUser.getEmail());
            redirectAttributes.addFlashAttribute("successMessage", 
                "Appointment booked successfully! Your appointment ID is: " + appointment.getId());
            return "redirect:/patient/appointments";
        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/patient/book-appointment";
        }
    }
    
    @GetMapping("/api/doctors/{departmentId}")
    @ResponseBody
    public ResponseEntity<List<Doctor>> getDoctorsByDepartment(@PathVariable Long departmentId) {
        List<Doctor> doctors = doctorRepository.findByDepartmentId(departmentId);
        return ResponseEntity.ok(doctors);
    }
    
    @GetMapping("/api/doctors/{doctorId}/slots")
    @ResponseBody
    public ResponseEntity<List<LocalTime>> getAvailableSlots(@PathVariable Long doctorId, 
                                                           @RequestParam String date) {
        try {
            LocalDate appointmentDate = LocalDate.parse(date);
            List<LocalTime> slots = appointmentService.getAvailableSlots(doctorId, appointmentDate);
            return ResponseEntity.ok(slots);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }
    
    @GetMapping("/profile")
    public String profile(Model model, Authentication authentication) {
        String email = authentication.getName();
        Optional<User> userOptional = userService.findByEmail(email);
        
        if (userOptional.isEmpty() || !userOptional.get().getRole().name().equals("PATIENT")) {
            return "redirect:/login?error=unauthorized";
        }

        User currentUser = userOptional.get();
        model.addAttribute("user", currentUser);
        
        // Find or create patient record
        Optional<Patient> patientOptional = patientRepository.findByUser(currentUser);
        if (patientOptional.isPresent()) {
            model.addAttribute("patient", patientOptional.get());
        } else {
            // Create a new patient record if it doesn't exist
            model.addAttribute("patient", new Patient());
        }
        
        return "patient/profile";
    }
    
    @GetMapping("/profile/edit")
    public String editProfile(Model model, Authentication authentication) {
        String email = authentication.getName();
        Optional<User> userOptional = userService.findByEmail(email);
        
        if (userOptional.isEmpty() || !userOptional.get().getRole().name().equals("PATIENT")) {
            return "redirect:/login?error=unauthorized";
        }

        User currentUser = userOptional.get();
        model.addAttribute("user", currentUser);
        
        // Find or create patient record
        Optional<Patient> patientOptional = patientRepository.findByUser(currentUser);
        Patient patient;
        if (patientOptional.isPresent()) {
            patient = patientOptional.get();
        } else {
            // Create a new patient record if it doesn't exist
            patient = new Patient();
            patient.setUser(currentUser);
            patient.setPatientId("PAT" + String.format("%06d", currentUser.getId()));
        }
        model.addAttribute("patient", patient);
        
        return "patient/profile-edit";
    }
    
    @PostMapping("/profile/edit")
    public String updateProfile(@Valid @ModelAttribute Patient patient, 
                              BindingResult result,
                              Authentication authentication,
                              RedirectAttributes redirectAttributes) {
        String email = authentication.getName();
        Optional<User> userOptional = userService.findByEmail(email);
        
        if (userOptional.isEmpty() || !userOptional.get().getRole().name().equals("PATIENT")) {
            return "redirect:/login?error=unauthorized";
        }

        User currentUser = userOptional.get();
        
        try {
            // Find existing patient record or create new one
            Optional<Patient> existingPatientOptional = patientRepository.findByUser(currentUser);
            Patient existingPatient;
            
            if (existingPatientOptional.isPresent()) {
                existingPatient = existingPatientOptional.get();
            } else {
                existingPatient = new Patient();
                existingPatient.setUser(currentUser);
                existingPatient.setPatientId("PAT" + String.format("%06d", currentUser.getId()));
            }
            
            // Update patient information
            existingPatient.setDateOfBirth(patient.getDateOfBirth());
            existingPatient.setGender(patient.getGender());
            existingPatient.setBloodGroup(patient.getBloodGroup());
            existingPatient.setEmergencyContactName(patient.getEmergencyContactName());
            existingPatient.setEmergencyContactPhone(patient.getEmergencyContactPhone());
            existingPatient.setMedicalHistory(patient.getMedicalHistory());
            existingPatient.setAllergies(patient.getAllergies());
            existingPatient.setCurrentMedications(patient.getCurrentMedications());
            existingPatient.setAddress(patient.getAddress());
            
            // Update user information
            currentUser.setPhoneNumber(patient.getUser().getPhoneNumber());
            
            // Save both user and patient
            userService.updateUser(currentUser);
            patientRepository.save(existingPatient);
            
            redirectAttributes.addFlashAttribute("success", "Profile updated successfully!");
            return "redirect:/patient/profile";
            
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Error updating profile: " + e.getMessage());
            return "redirect:/patient/profile/edit";
        }
    }
}
