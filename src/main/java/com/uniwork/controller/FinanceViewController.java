package com.uniwork.controller;

import com.uniwork.entity.Employer;
import com.uniwork.entity.FinanceTransaction;
import com.uniwork.entity.Role;
import com.uniwork.entity.ServicePackage;
import com.uniwork.entity.User;
import com.uniwork.repository.FinanceTransactionRepository;
import com.uniwork.repository.ServicePackageRepository;
import com.uniwork.service.EmployerService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Controller Phân hệ Tài Chính & Gói Dịch Vụ dùng dữ liệu thật từ Database (không dữ liệu ảo).
 */
@Controller
@RequiredArgsConstructor
public class FinanceViewController {

    private final ServicePackageRepository servicePackageRepository;
    private final FinanceTransactionRepository financeTransactionRepository;
    private final EmployerService employerService;

    private String formatVnd(long amount) {
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        return nf.format(amount) + "đ";
    }

    private User getSessionUser(HttpSession session) {
        return session != null ? (User) session.getAttribute("currentUser") : null;
    }

    @GetMapping("/employer/finance")
    public String employerFinance(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User user = getSessionUser(session);
        if (user == null || (user.getRole() != Role.COMPANY_ADMIN && user.getRole() != Role.SUPER_ADMIN)) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng đăng nhập tài khoản Nhà tuyển dụng!");
            return "redirect:/login";
        }

        Employer employer = employerService.getOrCreateEmployerForUser(user);
        List<ServicePackage> activePackages = servicePackageRepository.findByActiveTrueOrderByPriceAsc();
        List<FinanceTransaction> transactions = financeTransactionRepository.findByEmployerIdOrderByCreatedAtDesc(employer.getId());
        List<FinanceTransaction> approvedTx = financeTransactionRepository.findByEmployerIdAndStatusOrderByProcessedAtDesc(employer.getId(), "APPROVED");

        FinanceTransaction currentTx = approvedTx.isEmpty() ? null : approvedTx.get(0);
        ServicePackage activePkg = (currentTx != null) ? currentTx.getServicePackage() : null;

        model.addAttribute("employer", employer);
        model.addAttribute("packages", activePackages);
        model.addAttribute("transactions", transactions);
        model.addAttribute("activePackageName", currentTx != null ? currentTx.getPackageName() : "Chưa đăng ký gói");
        model.addAttribute("remainingQuota", activePkg != null ? activePkg.getJobQuota() : 0);
        model.addAttribute("expiryDate", (currentTx != null && activePkg != null && currentTx.getProcessedAt() != null)
                ? currentTx.getProcessedAt().plusDays(activePkg.getDurationDays()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                : "—");

        return "employer/finance";
    }

    @PostMapping("/employer/finance/subscribe")
    public String subscribePackage(@RequestParam("packageId") Long packageId,
                                   @RequestParam(value = "note", required = false) String note,
                                   HttpSession session,
                                   RedirectAttributes redirectAttributes) {
        User user = getSessionUser(session);
        if (user == null || (user.getRole() != Role.COMPANY_ADMIN && user.getRole() != Role.SUPER_ADMIN)) {
            return "redirect:/login";
        }

        ServicePackage pkg = servicePackageRepository.findById(packageId).orElse(null);
        if (pkg == null || !Boolean.TRUE.equals(pkg.getActive())) {
            redirectAttributes.addFlashAttribute("error", "Gói dịch vụ không tồn tại hoặc đã tạm ngừng bán.");
            return "redirect:/employer/finance";
        }

        Employer employer = employerService.getOrCreateEmployerForUser(user);
        String code = "INV-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-"
                + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        financeTransactionRepository.save(FinanceTransaction.builder()
                .invoiceCode(code)
                .employer(employer)
                .servicePackage(pkg)
                .packageName(pkg.getName())
                .amount(pkg.getPrice())
                .status("PENDING")
                .note(note != null ? note.trim() : null)
                .build());

        redirectAttributes.addFlashAttribute("success", "Đã tạo hóa đơn " + code + " thành công và gửi Super Admin duyệt.");
        return "redirect:/employer/finance";
    }

    @GetMapping("/admin/finance")
    public String adminFinance(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User user = getSessionUser(session);
        if (user == null || user.getRole() != Role.SUPER_ADMIN) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng đăng nhập tài khoản Super Admin!");
            return "redirect:/login";
        }

        List<FinanceTransaction> transactions = financeTransactionRepository.findAllByOrderByCreatedAtDesc();
        List<ServicePackage> packages = servicePackageRepository.findAllByOrderByCreatedAtDesc();
        Long revenueVal = financeTransactionRepository.sumApprovedRevenue();
        long revenue = revenueVal != null ? revenueVal : 0L;
        long approvedCount = financeTransactionRepository.countByStatus("APPROVED");
        long rejectedCount = financeTransactionRepository.countByStatus("REJECTED");

        model.addAttribute("monthlyRevenue", formatVnd(revenue));
        model.addAttribute("averageOrderValue", formatVnd(approvedCount > 0 ? revenue / approvedCount : 0L));
        model.addAttribute("pendingCount", financeTransactionRepository.countByStatus("PENDING"));
        model.addAttribute("soldCount", approvedCount);
        model.addAttribute("approvedCount", approvedCount);
        model.addAttribute("rejectedCount", rejectedCount);
        model.addAttribute("transactions", transactions);
        model.addAttribute("packages", packages);
        return "admin/finance";
    }

    @PostMapping("/admin/finance/transactions/{id}/approve")
    public String approveTransaction(@PathVariable("id") Long id, HttpSession session, RedirectAttributes redirectAttributes) {
        User user = getSessionUser(session);
        if (user == null || user.getRole() != Role.SUPER_ADMIN) {
            return "redirect:/login";
        }

        financeTransactionRepository.findById(id).ifPresentOrElse(tx -> {
            tx.setStatus("APPROVED");
            tx.setProcessedAt(LocalDateTime.now());
            financeTransactionRepository.save(tx);
            redirectAttributes.addFlashAttribute("success", "Đã duyệt hóa đơn " + tx.getInvoiceCode() + ".");
        }, () -> redirectAttributes.addFlashAttribute("error", "Không tìm thấy hóa đơn."));

        return "redirect:/admin/finance";
    }

    @PostMapping("/admin/finance/transactions/{id}/reject")
    public String rejectTransaction(@PathVariable("id") Long id, HttpSession session, RedirectAttributes redirectAttributes) {
        User user = getSessionUser(session);
        if (user == null || user.getRole() != Role.SUPER_ADMIN) {
            return "redirect:/login";
        }

        financeTransactionRepository.findById(id).ifPresentOrElse(tx -> {
            tx.setStatus("REJECTED");
            tx.setProcessedAt(LocalDateTime.now());
            financeTransactionRepository.save(tx);
            redirectAttributes.addFlashAttribute("warning", "Đã từ chối hóa đơn " + tx.getInvoiceCode() + ".");
        }, () -> redirectAttributes.addFlashAttribute("error", "Không tìm thấy hóa đơn."));

        return "redirect:/admin/finance";
    }

    @PostMapping("/admin/finance/packages")
    public String createPackage(@RequestParam("name") String name,
                                @RequestParam("price") Long price,
                                @RequestParam("jobQuota") Integer jobQuota,
                                @RequestParam("durationDays") Integer durationDays,
                                @RequestParam(value = "description", required = false) String description,
                                HttpSession session,
                                RedirectAttributes redirectAttributes) {
        User user = getSessionUser(session);
        if (user == null || user.getRole() != Role.SUPER_ADMIN) {
            return "redirect:/login";
        }

        if (name == null || name.isBlank() || price == null || price < 0 || jobQuota == null || jobQuota <= 0 || durationDays == null || durationDays <= 0) {
            redirectAttributes.addFlashAttribute("error", "Thông tin gói dịch vụ không hợp lệ.");
            return "redirect:/admin/finance";
        }

        servicePackageRepository.save(ServicePackage.builder()
                .name(name.trim())
                .price(price)
                .jobQuota(jobQuota)
                .durationDays(durationDays)
                .description(description != null ? description.trim() : "")
                .active(true)
                .build());

        redirectAttributes.addFlashAttribute("success", "Đã thêm gói dịch vụ '" + name.trim() + "' thành công.");
        return "redirect:/admin/finance";
    }

    @PostMapping("/admin/finance/packages/{id}/toggle")
    public String togglePackage(@PathVariable("id") Long id, HttpSession session, RedirectAttributes redirectAttributes) {
        User user = getSessionUser(session);
        if (user == null || user.getRole() != Role.SUPER_ADMIN) {
            return "redirect:/login";
        }

        servicePackageRepository.findById(id).ifPresent(pkg -> {
            pkg.setActive(!Boolean.TRUE.equals(pkg.getActive()));
            servicePackageRepository.save(pkg);
            redirectAttributes.addFlashAttribute("success", "Đã cập nhật trạng thái gói '" + pkg.getName() + "'.");
        });

        return "redirect:/admin/finance";
    }
}
