package pos.api.controller;

import pos.api.dto.ShiftSyncRequest;
import pos.api.dto.SkuSyncResponse;
import pos.api.dto.TransactionSyncRequest;
import pos.api.dto.UserSyncResponse;
import pos.api.service.SyncService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sync")
public class SyncController {

    private final SyncService syncService;

    public SyncController(SyncService syncService) {
        this.syncService = syncService;
    }

    @GetMapping("/sku")
    public SkuSyncResponse syncSku(
            @RequestParam int siteId,
            @RequestParam(defaultValue = "0") long sinceVersion,
            @RequestParam(defaultValue = "500") int limit
    ) {
        return syncService.getDeltaSkus(siteId, sinceVersion, limit);
    }

    @GetMapping("/users")
    public UserSyncResponse syncUsers(
            @RequestParam(defaultValue = "0") long sinceVersion,
            @RequestParam(defaultValue = "500") int limit
    ) {
        return syncService.getDeltaUsers(sinceVersion, limit);
    }

    @PostMapping("/shifts")
    public ResponseEntity<Void> syncShift(@Valid @RequestBody ShiftSyncRequest request) {
        boolean created = syncService.syncShift(request);
        return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK).build();
    }

    @PostMapping("/transactions")
    public ResponseEntity<Void> syncTransaction(@Valid @RequestBody TransactionSyncRequest request) {
        boolean created = syncService.syncTransaction(request);
        return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK).build();
    }
}
