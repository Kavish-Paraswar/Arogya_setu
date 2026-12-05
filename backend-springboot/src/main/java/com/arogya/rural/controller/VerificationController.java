package com.arogya.rural.controller;
import com.arogya.rural.service.*;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.dto.request.RegisterRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import java.util.*;
@RestController @RequestMapping("/api/doctors/verification") @RequiredArgsConstructor @PreAuthorize("hasRole('DOCTOR')")
public class VerificationController {
    private final VerificationService verification;
    private final VerificationDocumentService documents;
    private final AdminQueryService queries;
    @GetMapping("/specializations") public Object specializations() { return verification.specializationOptions(); }
    @GetMapping("/me") public Object me(@AuthenticationPrincipal UserPrincipal user) { return queries.detail("doctors",verification.own(user).getId()); }
    @PatchMapping("/me") public Object update(@AuthenticationPrincipal UserPrincipal user,@RequestBody RegisterRequest request) { verification.update(user,request); return me(user); }
    @PostMapping("/submit") public Object submit(@AuthenticationPrincipal UserPrincipal user) { verification.submit(user); return me(user); }
    @PostMapping("/documents") public Object upload(@AuthenticationPrincipal UserPrincipal user,@RequestParam String documentType,@RequestParam MultipartFile file) throws java.io.IOException { return documents.upload(user,documentType,file); }
    @DeleteMapping("/documents/{id}") public Object delete(@AuthenticationPrincipal UserPrincipal user,@PathVariable Long id) { documents.delete(user,id); return Map.of("deleted",true); }
    @GetMapping("/documents/{id}") public ResponseEntity<byte[]> get(@AuthenticationPrincipal UserPrincipal user,@PathVariable Long id,@RequestParam(defaultValue="false") boolean download) throws java.io.IOException { return file(documents,user,id,download); }
    public static ResponseEntity<byte[]> file(VerificationDocumentService service,UserPrincipal user,Long id,boolean download) throws java.io.IOException {
        var doc=service.authorized(user,id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(doc.getMimeType())).header("Content-Disposition",ContentDisposition.builder(download?"attachment":"inline").filename(doc.getOriginalFileName(),java.nio.charset.StandardCharsets.UTF_8).build().toString()).header("Cache-Control","no-store").header("X-Content-Type-Options","nosniff").header("Content-Security-Policy","sandbox").body(service.read(doc));
    }
}
