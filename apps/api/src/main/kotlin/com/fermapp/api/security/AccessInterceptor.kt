package com.fermapp.api.security

import com.fermapp.api.common.error.Errors
import com.fermapp.api.persistence.repository.FarmMembershipRepository
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.HandlerInterceptor

/**
 * Enforces [Access] before the handler runs, and before a multipart body is read,
 * so anonymous uploads never reach memory: 401 without a valid token, 403 for a role outside
 * the group.
 */
@Component
class AccessInterceptor(private val memberships: FarmMembershipRepository) : HandlerInterceptor {

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        if (handler !is HandlerMethod) {
            return true
        }
        val access = accessOf(handler)
        if (access == null || access.value == AccessGroup.PUBLIC) {
            return true
        }
        val tokenAuth = current()
        if (tokenAuth == null) {
            val tokenError = request.getAttribute(JwtAuthenticationFilter.TOKEN_ERROR_ATTRIBUTE)
            throw if (tokenError != null) Errors.unauthorized(tokenError.toString()) else Errors.unauthorized()
        }
        // The token's farm and role are a snapshot from when it was issued. A member who was
        // removed or given another role must lose the old rights at once, not when the token
        // expires, so the membership is read again on every protected request.
        val membership = memberships.findByFarmIdAndUserId(tokenAuth.farmId, tokenAuth.userId).orElse(null)
            ?: throw Errors.unauthorized(JwtService.EXPIRED_MESSAGE)
        val auth = if (membership.role == tokenAuth.role) tokenAuth else tokenAuth.copy(role = membership.role)
        if (auth !== tokenAuth) {
            val previous = SecurityContextHolder.getContext().authentication
            SecurityContextHolder.getContext().authentication = FarmAuthentication(auth, previous.credentials as String)
        }
        if (!access.value.allows(auth.role)) {
            throw Errors.forbidden()
        }
        request.setAttribute(AUTH_ATTRIBUTE, auth)
        return true
    }

    companion object {
        @JvmField
        val AUTH_ATTRIBUTE: String = AccessInterceptor::class.java.name + ".auth"

        @JvmStatic
        fun accessOf(method: HandlerMethod): Access? =
            method.getMethodAnnotation(Access::class.java) ?: method.beanType.getAnnotation(Access::class.java)

        @JvmStatic
        fun current(): AuthContext? = (SecurityContextHolder.getContext().authentication as? FarmAuthentication)?.principal
    }
}
