package com.example.campusblog.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;
import java.util.List;

/** 视频（v2.0.0 新增） */
@TableName("videos")
public class Video {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String description;

    private String url;

    @TableField("embed_url")
    private String embedUrl;

    @TableField("source_type")
    private String sourceType;

    @TableField("cover_gradient")
    private String coverGradient;

    /** 封面图（v3.0.1，videos.cover_image 列由 SchemaMigrator 幂等补齐，原生 SQL 读写） */
    @TableField(exist = false)
    private String coverImage;

    @TableField("category_id")
    private Long categoryId;

    @TableField("author_id")
    private Long authorId;

    private String duration;

    @TableField("is_short")
    private Integer isShort;

    @TableField("view_count")
    private Integer viewCount;

    @TableField("like_count")
    private Integer likeCount;

    @TableField("favorite_count")
    private Integer favoriteCount;

    @TableField("comment_count")
    private Integer commentCount;

    @TableField("share_count")
    private Integer shareCount;

    private Integer status;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    /** 作者昵称（关联 users 表填充，不对应 videos 列） */
    @TableField(exist = false)
    private String authorName;

    /** 作者头像（关联 users 表填充，不对应 videos 列） */
    @TableField(exist = false)
    private String authorAvatar;

    /** 标签名列表（关联 video_tags/tags 填充） */
    @TableField(exist = false)
    private List<String> tags;

    /** 当前用户是否已点赞（传 userId 时填充） */
    @TableField(exist = false)
    private Boolean liked = false;

    /** 当前用户是否已收藏（传 userId 时填充） */
    @TableField(exist = false)
    private Boolean favorited = false;

    /** 当前用户是否已关注作者（详情接口填充） */
    @TableField(exist = false)
    private Boolean subscribed = false;

    /** 搜索相关性得分（SearchController 填充，不对应 videos 列） */
    @TableField(exist = false)
    private Double score;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getEmbedUrl() { return embedUrl; }
    public void setEmbedUrl(String embedUrl) { this.embedUrl = embedUrl; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getCoverGradient() { return coverGradient; }
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public void setCoverGradient(String coverGradient) { this.coverGradient = coverGradient; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public Long getAuthorId() { return authorId; }
    public void setAuthorId(Long authorId) { this.authorId = authorId; }
    public String getDuration() { return duration; }
    public void setDuration(String duration) { this.duration = duration; }
    public Integer getIsShort() { return isShort; }
    public void setIsShort(Integer isShort) { this.isShort = isShort; }
    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }
    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
    public Integer getFavoriteCount() { return favoriteCount; }
    public void setFavoriteCount(Integer favoriteCount) { this.favoriteCount = favoriteCount; }
    public Integer getCommentCount() { return commentCount; }
    public void setCommentCount(Integer commentCount) { this.commentCount = commentCount; }
    public Integer getShareCount() { return shareCount; }
    public void setShareCount(Integer shareCount) { this.shareCount = shareCount; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
    public String getAuthorAvatar() { return authorAvatar; }
    public void setAuthorAvatar(String authorAvatar) { this.authorAvatar = authorAvatar; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public Boolean getLiked() { return liked; }
    public void setLiked(Boolean liked) { this.liked = liked; }
    public Boolean getFavorited() { return favorited; }
    public void setFavorited(Boolean favorited) { this.favorited = favorited; }
    public Boolean getSubscribed() { return subscribed; }
    public void setSubscribed(Boolean subscribed) { this.subscribed = subscribed; }
    public Double getScore() { return score; }
    public void setScore(Double score) { this.score = score; }
}
