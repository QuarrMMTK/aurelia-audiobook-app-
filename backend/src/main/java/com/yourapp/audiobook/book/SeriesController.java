package com.yourapp.audiobook.book;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SeriesController {

    private final BookSeriesService seriesService;

    public SeriesController(BookSeriesService seriesService) {
        this.seriesService = seriesService;
    }

    @GetMapping("/series")
    public ApiResponse<List<BookDtos.SeriesSummaryResponse>> listPublic() {
        return ApiResponse.ok(seriesService.listPublicSeries());
    }

    @GetMapping("/series/{seriesId}")
    public ApiResponse<BookDtos.SeriesDetailResponse> detail(
            @PathVariable UUID seriesId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(seriesService.getSeriesDetail(seriesId, principal));
    }

    @GetMapping("/studio/series")
    @PreAuthorize("hasAnyRole('UPLOADER', 'SUPER_ADMIN')")
    public ApiResponse<List<BookDtos.SeriesSummaryResponse>> listStudio(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(seriesService.listStudioSeries(principal));
    }

    @PostMapping("/studio/series")
    @PreAuthorize("hasAnyRole('UPLOADER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BookDtos.SeriesSummaryResponse>> create(
            @Valid @RequestBody BookDtos.CreateSeriesRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Series created", seriesService.createSeries(request, principal)));
    }

    @PutMapping("/studio/series/{seriesId}")
    @PreAuthorize("hasAnyRole('UPLOADER', 'SUPER_ADMIN')")
    public ApiResponse<BookDtos.SeriesSummaryResponse> update(
            @PathVariable UUID seriesId,
            @Valid @RequestBody BookDtos.UpdateSeriesRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Series updated", seriesService.updateSeries(seriesId, request, principal));
    }

    @DeleteMapping("/studio/series/{seriesId}")
    @PreAuthorize("hasAnyRole('UPLOADER', 'SUPER_ADMIN')")
    public ApiResponse<Void> delete(
            @PathVariable UUID seriesId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        seriesService.deleteSeries(seriesId, principal);
        return ApiResponse.okMessage("Series deleted");
    }
}
