<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/views/template/head.jsp" %>
<%@ include file="/WEB-INF/views/template/nav.jsp" %>
<div class="mt-3">
    <%@ include file="/WEB-INF/views/template/message.jsp" %>
    <h1 class="h4 text-center mb-1"><c:out value="${title}"/></h1>
    <p class="text-center text-secondary">${result.totalCount} respuesta(s)</p>

    <c:if test="${result.totalCount == 0}">
        <p class="text-center text-secondary">Esta encuesta aún no tiene respuestas.</p>
    </c:if>
    <c:if test="${summary.totalCount > 0}">
        <div class="card mb-4">
            <div class="card-body">
                <h2 class="card-title h5 text-center">Media: ${average} de 5</h2>
                <c:forEach items="${summary.counts}" var="row">
                    <div class="d-flex align-items-center gap-2">
                        <span class="text-nowrap">${row.stars} <span class="stars" aria-hidden="true">&#9733;</span></span>
                        <progress class="flex-grow-1" max="${summary.totalCount}" value="${row.count}"
                                  aria-label="Respuestas con ${row.stars} estrellas"></progress>
                        <span>${row.count}</span>
                    </div>
                </c:forEach>
            </div>
        </div>
    </c:if>
    <c:forEach items="${result.items}" var="item">
        <div class="card mb-3">
            <div class="card-body">
                <div class="d-flex justify-content-between align-items-center">
                    <strong><c:out value="${item.userName}"/></strong>
                    <span class="stars" title="${item.stars} de 5 estrellas">
                        <c:forEach begin="1" end="5" var="i">${i le item.stars ? '&#9733;' : '&#9734;'}</c:forEach>
                    </span>
                </div>
                <c:if test="${not empty item.comment}">
                    <p class="card-text mt-2 mb-0"><c:out value="${item.comment}"/></p>
                </c:if>
            </div>
        </div>
    </c:forEach>

    <jsp:include page="/WEB-INF/views/template/pager.jsp">
        <jsp:param name="baseUrl" value="${pageContext.request.contextPath}/Answer/Answers/${pollId}"/>
    </jsp:include>
</div>
<%@ include file="/WEB-INF/views/template/scripts.jsp" %>
