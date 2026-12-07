package com.arogya.rural.service;

import com.arogya.rural.dto.response.NotificationResponse;
import com.arogya.rural.entity.Notification;
import com.arogya.rural.entity.User;
import com.arogya.rural.exception.ResourceNotFoundException;
import com.arogya.rural.mapper.ResponseMapper;
import com.arogya.rural.repository.NotificationRepository;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ResponseMapper responseMapper;

    @Transactional(readOnly = true)
    public List<NotificationResponse> listNotifications(UserPrincipal currentUser) {
        return notificationRepository.findByUserIdOrderByIdDesc(currentUser.getId())
                .stream()
                .map(responseMapper::toNotificationResponse)
                .toList();
    }

    @Transactional(readOnly=true)
    public Object page(UserPrincipal user,int page,int limit) {
        if(page<1 || limit<1) throw new com.arogya.rural.exception.BadRequestException("Invalid pagination");
        var result=notificationRepository.findByUserIdOrderByIdDesc(user.getId(),org.springframework.data.domain.PageRequest.of(page-1,Math.min(limit,100)));
        return java.util.Map.of("items",result.map(responseMapper::toNotificationResponse).getContent(),"page",page,"totalPages",result.getTotalPages(),"total",result.getTotalElements(),"unread",notificationRepository.countByUserIdAndReadFalse(user.getId()));
    }
    @Transactional(readOnly=true) public long unread(UserPrincipal user) {return notificationRepository.countByUserIdAndReadFalse(user.getId());}
    @Transactional public void readAll(UserPrincipal user) {notificationRepository.markAllRead(user.getId());}
    @Transactional
    public NotificationResponse createForUser(User user, String title, String message, String type) {
        Notification notification = new Notification(user, title, message, type);
        return responseMapper.toNotificationResponse(notificationRepository.save(notification));
    }

    /** Caller holds the voice control lock for the full approval transaction. */
    @Transactional
    public NotificationResponse createForUserOnce(User user,String title,String message,String type,String key) {
        return notificationRepository.findByDeliveryKeyAndUserId(key,user.getId()).map(responseMapper::toNotificationResponse)
                .orElseGet(()->{
                    var notification=new Notification(user,title,message,type);notification.setDeliveryKey(key);
                    return responseMapper.toNotificationResponse(notificationRepository.save(notification));
                });
    }

    @Transactional
    public NotificationResponse markRead(UserPrincipal currentUser, Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Not found"));
        if (!notification.getUser().getId().equals(currentUser.getId())) {
            throw new ResourceNotFoundException("Not found");
        }

        notification.setRead(true);
        return responseMapper.toNotificationResponse(notificationRepository.save(notification));
    }
}
