package com.sonchae.notification.mapper;

import com.sonchae.notification.domain.Notification;
import com.sonchae.notification.mapper.dto.NotificationCursor;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NotificationMapper {

    /** 생성된 id 는 각 객체에 채워진다 */
    int insertAll(@Param("notifications") List<Notification> notifications);

    List<Notification> findByUserId(@Param("userId") Long userId, @Param("cursor") NotificationCursor cursor,
                                    @Param("limit") int limit);

    int countUnread(@Param("userId") Long userId);

    /** 이미 읽은 알림이면 처음 읽은 시각을 유지한다. 없거나 남의 알림이면 0 */
    int markRead(@Param("userId") Long userId, @Param("notificationId") Long notificationId,
                 @Param("now") LocalDateTime now);

    int markAllRead(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    /** 회원 탈퇴 시 전부 삭제. */
    int deleteByUserId(@Param("userId") Long userId);
}
