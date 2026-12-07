package com.arogya.rural.controller;
import com.arogya.rural.service.*;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.*;
import java.util.*;
@RestController @RequestMapping("/api/admin") @RequiredArgsConstructor @PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminQueryService queries;
    private final AccountRecoveryService recovery;
    @PostMapping("/{kind:doctors|patients}/{id}/password-reset") public Object reset(@AuthenticationPrincipal UserPrincipal admin,@PathVariable String kind,@PathVariable Long id,@jakarta.validation.Valid @RequestBody com.arogya.rural.dto.request.AdminPasswordResetRequest request) {recovery.reset(admin,kind,id,request);return Map.of("message","Password reset; existing sessions invalidated");}

    private final VerificationService verification;
    private final AdminActionService actions;
    private final VerificationDocumentService documents;
    @GetMapping({"/dashboard","/reports/summary"}) public Object summary(@RequestParam Map<String,String> params) { return queries.summary(params); }
    @GetMapping("/{kind:doctors|patients|appointments|schedules|invoices|audit-logs}") public Object list(@PathVariable String kind,@RequestParam Map<String,String> params) { return queries.list(kind,params); }
    @GetMapping("/{kind:doctors|patients|invoices}/{id}") public Object detail(@PathVariable String kind,@PathVariable Long id) { return queries.detail(kind,id); }
    @PostMapping("/doctors/{id}/{action:verify|reject}") public Object review(@AuthenticationPrincipal UserPrincipal admin,@PathVariable Long id,@PathVariable String action,@RequestBody Map<String,String> body) {
        verification.review(admin,id,action.equals("verify"),body); return queries.detail("doctors",id);
    }
    @PostMapping("/{kind:doctors|patients}/{id}/{action:suspend|reactivate}") public Object account(@AuthenticationPrincipal UserPrincipal admin,@PathVariable String kind,@PathVariable Long id,@PathVariable String action,@RequestBody Map<String,String> body) {
        actions.account(admin,kind,id,action.equals("suspend"),body.get("reason")); return queries.detail(kind,id);
    }
    @PatchMapping("/invoices/{id}/status") public Object payment(@AuthenticationPrincipal UserPrincipal admin,@PathVariable Long id,@RequestBody Map<String,String> body) { actions.payment(admin,id,body.get("paymentStatus")); return queries.detail("invoices",id); }
    @GetMapping("/doctors/{id}/documents/{documentId}") public ResponseEntity<byte[]> document(@AuthenticationPrincipal UserPrincipal admin,@PathVariable Long id,@PathVariable Long documentId,@RequestParam(defaultValue="false") boolean download) throws java.io.IOException {
        // Validate the document belongs to the doctor in the requested URL.
        Map<String,Object> detail=queries.detail("doctors",id);
        boolean belongs=((java.util.List<com.arogya.rural.entity.DoctorVerificationDocument>)detail.get("documents")).stream().anyMatch(d->d.getId().equals(documentId));
        if(!belongs) throw new ResourceNotFoundException("Document not found");
        return VerificationController.file(documents,admin,documentId,download);
    }
    @GetMapping(value="/exports/{kind:doctors|appointments|billing}.csv",produces="text/csv") public void csv(@PathVariable String kind,@RequestParam Map<String,String> params, jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        String collection=kind.equals("billing")?"invoices":kind;
        List<String> fields=switch(kind) { case "doctors"->List.of("name","email","specialization","medicalCouncilName","medicalCouncilRegistrationNumber","internalRegistrationId","verificationStatus","accountStatus","createdAt"); case "appointments"->List.of("id","patient","doctor","internalRegistrationId","date","time","location","status"); default->List.of("invoiceNumber","appointmentId","patient","doctor","doctorProviderIdSnapshot","date","amount","paymentStatus"); };
        Map<String,String> filters=new HashMap<>(params); filters.put("limit","100"); filters.put("page","1");
        // Validate filters before committing headers. Fetch and write one page at a time.
        Map<String,Object> result=queries.list(collection,filters);
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition","attachment; filename=arogya-"+kind+".csv");
        response.setHeader("Cache-Control","no-store");
        var writer=response.getWriter(); writer.write(String.join(",",fields)+"\r\n");
        int page=1;
        while(true) {
            for(Map<String,Object> row:(List<Map<String,Object>>)result.get("items")) {
                writer.write(fields.stream().map(key->cell(row.get(key))).collect(java.util.stream.Collectors.joining(","))+"\r\n");
            }
            writer.flush();
            if(page>=((Number)result.get("totalPages")).longValue()) break;
            filters.put("page",Integer.toString(++page)); result=queries.list(collection,filters);
        }
    }

    private String cell(Object v) { String s=Objects.toString(v,""); if(s.matches("(?s)^[\\s]*[=+@-].*") || s.startsWith("\t") || s.startsWith("\r")) s="'"+s; return "\""+s.replace("\"","\"\"")+"\""; }
}
