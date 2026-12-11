package com.zjj.mcp.community.pojo.vo;

import lombok.Data;

/**
 * 能力广场里的公开能力展示信息。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class CommunityCapabilityRes {

    private String capabilityType;
    private String capabilityCode;
    private String name;
    private String description;
    private String category;
    /** 能力定义（文本/模板/脚本等，按类型含义不同） */
    private String definition;
    /** 点赞数 */
    private Long likeCount;
    /** 当前登录用户是否已点赞 */
    private Boolean likedByMe;
}
